package ai.recallai.core.rag

import ai.recallai.core.llm.LlmEngine
import ai.recallai.core.store.RecallDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

data class AskResult(
    val answer: String,
    val sources: List<SearchHit>,
)

class AskPipeline(
    private val semanticSearch: SemanticSearch,
    private val llm: LlmEngine,
    private val db: RecallDatabase,
) {
    private val retrievalContext = RetrievalContext(db)

    suspend fun search(query: String, topK: Int = 8): SearchResult {
        val memories = db.memoryDao().listAll()
        val timeFilter = TimeFilter.memoryIdsForPhrase(
            query,
            memories.map { it.id to it.createdAt },
        )
        val scopeHint = MemoryScopeResolver.resolve(query, memories, timeFilter)
        return semanticSearch.search(
            query = query,
            topK = maxOf(topK, 12),
            memoryIds = scopeHint.memoryIds ?: timeFilter,
            scopeHint = scopeHint,
        )
    }

    suspend fun searchHits(query: String, topK: Int = 8): List<SearchHit> =
        search(query, topK).hits

    suspend fun ask(query: String, topK: Int = 8): AskResult {
        val result = search(query, topK)
        llm.ensureLoaded()
        val system = PromptBuilder.systemPrompt(
            singleMemory = result.scope.singleMemory,
            multiMemory = MemoryScopeResolver.looksLikeMultiMemoryQuestion(query),
        )
        val user = buildUserPrompt(query, result)
        val answer = buildString {
            llm.generate(system, user).collect { append(it) }
        }
        return AskResult(answer.trim(), result.hits)
    }

    fun askStream(query: String, topK: Int = 8): Flow<AskResult> = flow {
        val result = search(query, topK)
        llm.ensureLoaded()
        val system = PromptBuilder.systemPrompt(
            singleMemory = result.scope.singleMemory,
            multiMemory = MemoryScopeResolver.looksLikeMultiMemoryQuestion(query),
        )
        val user = buildUserPrompt(query, result)
        val buf = StringBuilder()
        llm.generate(system, user).collect { chunk ->
            buf.append(chunk)
            emit(AskResult(buf.toString(), result.hits))
        }
        emit(AskResult(buf.toString().trim(), result.hits))
    }

    suspend fun generateStream(query: String, hits: List<SearchHit>): Flow<AskResult> = flow {
        val memories = db.memoryDao().listAll()
        val scopeHint = MemoryScopeResolver.resolve(query, memories, null)
        val scope = if (hits.map { it.memoryId }.distinct().size == 1) {
            scopeHint.copy(singleMemory = true, memoryIds = listOf(hits.first().memoryId))
        } else {
            scopeHint
        }
        val result = SearchResult(hits, scope)
        llm.ensureLoaded()
        val system = PromptBuilder.systemPrompt(
            singleMemory = result.scope.singleMemory,
            multiMemory = MemoryScopeResolver.looksLikeMultiMemoryQuestion(query),
        )
        val user = buildUserPrompt(query, result)
        val buf = StringBuilder()
        llm.generate(system, user).collect { chunk ->
            buf.append(chunk)
            emit(AskResult(buf.toString(), result.hits))
        }
        emit(AskResult(buf.toString().trim(), result.hits))
    }

    private suspend fun buildUserPrompt(query: String, result: SearchResult): String {
        val context = retrievalContext.build(result.hits, query, result.scope)
        return PromptBuilder.userPrompt(
            query,
            context,
            singleMemory = result.scope.singleMemory,
            multiMemory = MemoryScopeResolver.looksLikeMultiMemoryQuestion(query),
        )
    }
}
