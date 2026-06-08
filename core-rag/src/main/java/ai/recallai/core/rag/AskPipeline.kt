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
    private val search: SemanticSearch,
    private val llm: LlmEngine,
    private val db: RecallDatabase,
) {
    suspend fun searchHits(query: String, topK: Int = 8): List<SearchHit> {
        val memories = db.memoryDao().listAll()
        val timeFilter = TimeFilter.memoryIdsForPhrase(
            query,
            memories.map { it.id to it.createdAt },
        )
        return search.search(query, topK = maxOf(topK, 12), memoryIds = timeFilter)
    }

    suspend fun ask(query: String, topK: Int = 8): AskResult {
        val hits = searchHits(query, topK)
        llm.ensureLoaded()
        val system = PromptBuilder.systemPrompt()
        val user = PromptBuilder.userPrompt(query, hits)
        val answer = buildString {
            llm.generate(system, user).collect { append(it) }
        }
        return AskResult(answer.trim(), hits)
    }

    fun askStream(query: String, topK: Int = 8): Flow<AskResult> = flow {
        val hits = searchHits(query, topK)
        llm.ensureLoaded()
        val system = PromptBuilder.systemPrompt()
        val user = PromptBuilder.userPrompt(query, hits)
        val buf = StringBuilder()
        llm.generate(system, user).collect { chunk ->
            buf.append(chunk)
            emit(AskResult(buf.toString(), hits))
        }
        emit(AskResult(buf.toString().trim(), hits))
    }

    fun generateStream(query: String, hits: List<SearchHit>): Flow<AskResult> = flow {
        llm.ensureLoaded()
        val system = PromptBuilder.systemPrompt()
        val user = PromptBuilder.userPrompt(query, hits)
        val buf = StringBuilder()
        llm.generate(system, user).collect { chunk ->
            buf.append(chunk)
            emit(AskResult(buf.toString(), hits))
        }
        emit(AskResult(buf.toString().trim(), hits))
    }
}
