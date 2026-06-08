package ai.recallai.core.rag

import ai.recallai.core.embed.OnnxMiniLmEmbedder
import ai.recallai.core.store.EmbeddingCodec
import ai.recallai.core.store.RecallDatabase
import ai.recallai.core.store.entity.MemoryEntity
import ai.recallai.core.store.entity.SegmentEntity
import android.util.Log

data class SearchHit(
    val segment: SegmentEntity,
    val score: Float,
    val memoryId: String,
    val memoryTitle: String,
    val memoryScore: Float = 0f,
)

private data class MemoryRank(
    val memoryId: String,
    val title: String,
    val score: Float,
)

class SemanticSearch(
    private val db: RecallDatabase,
    private val embedder: OnnxMiniLmEmbedder,
) {
    private val indexer = MemoryEmbeddingIndexer(db, embedder)

    suspend fun search(query: String, topK: Int = 8, memoryIds: List<String>? = null): List<SearchHit> {
        indexer.backfillMissing()

        val expanded = QueryProcessor.expandedQueries(query)
        if (expanded.isEmpty()) return emptyList()

        val queryVec = QueryProcessor.averageVectors(expanded.map { embedder.embed(it) })
        val keywords = QueryProcessor.keywords(query)

        val memories = db.memoryDao().listAll()
            .filter { memoryIds == null || it.id in memoryIds }

        val memoryRanks = rankMemories(memories, queryVec, keywords)
        val focusMemoryIds = selectFocusMemories(memoryRanks)

        val segmentHits = rankSegments(queryVec, keywords, memories, focusMemoryIds, memoryRanks)
        return diversify(segmentHits, topK)
    }

    private suspend fun rankMemories(
        memories: List<MemoryEntity>,
        queryVec: FloatArray,
        keywords: List<String>,
    ): List<MemoryRank> {
        val embeddingByMemory = db.memoryEmbeddingDao().all().associateBy { it.memoryId }
        return memories.mapNotNull { memory ->
            val row = embeddingByMemory[memory.id]
            val semantic = row?.let {
                EmbeddingCodec.cosine(queryVec, EmbeddingCodec.fromBytes(it.embedding))
            } ?: 0f
            val lexical = lexicalMemoryScore(memory, keywords)
            val score = semantic * 0.75f + lexical * 0.25f
            if (score < 0.08f && lexical < 0.05f) return@mapNotNull null
            MemoryRank(memory.id, memory.title, score.coerceIn(0f, 1.5f))
        }.sortedByDescending { it.score }
    }

    private fun selectFocusMemories(ranks: List<MemoryRank>): Set<String> {
        if (ranks.isEmpty()) return emptySet()
        val top = ranks.take(4).filter { it.score >= 0.2f }.map { it.memoryId }.toSet()
        return top.ifEmpty { setOf(ranks.first().memoryId) }
    }

    private suspend fun rankSegments(
        queryVec: FloatArray,
        keywords: List<String>,
        memories: List<MemoryEntity>,
        focusMemoryIds: Set<String>,
        memoryRanks: List<MemoryRank>,
    ): List<SearchHit> {
        val memoryById = memories.associateBy { it.id }
        val memoryScoreById = memoryRanks.associate { it.memoryId to it.score }
        val allEmbeddings = db.segmentEmbeddingDao().all()

        return allEmbeddings.mapNotNull { row ->
            val seg = db.segmentDao().getById(row.segmentId) ?: return@mapNotNull null
            val memory = memoryById[seg.memoryId] ?: return@mapNotNull null

            val segmentScore = EmbeddingCodec.cosine(queryVec, EmbeddingCodec.fromBytes(row.embedding))
            val memoryScore = memoryScoreById[seg.memoryId] ?: 0f
            val lexical = lexicalSegmentScore(memory, seg, keywords)
            val focusBoost = if (seg.memoryId in focusMemoryIds) 0.08f else 0f

            val combined = segmentScore * 0.55f +
                memoryScore * 0.30f +
                lexical * 0.15f +
                focusBoost

            if (combined < 0.12f) return@mapNotNull null

            SearchHit(
                segment = seg,
                score = combined,
                memoryId = seg.memoryId,
                memoryTitle = memory.title,
                memoryScore = memoryScore,
            )
        }.sortedByDescending { it.score }
    }

    private fun diversify(hits: List<SearchHit>, topK: Int): List<SearchHit> {
        val out = mutableListOf<SearchHit>()
        val perMemory = mutableMapOf<String, Int>()
        val maxPerMemory = 3
        for (hit in hits) {
            val count = perMemory.getOrDefault(hit.memoryId, 0)
            if (count >= maxPerMemory) continue
            out.add(hit)
            perMemory[hit.memoryId] = count + 1
            if (out.size >= topK) break
        }
        Log.i(TAG, "search topK=$topK hits=${out.size} memories=${perMemory.keys.size}")
        return out
    }

    private fun lexicalMemoryScore(memory: MemoryEntity, keywords: List<String>): Float {
        if (keywords.isEmpty()) return 0f
        val hay = buildString {
            append(memory.title.lowercase())
            memory.summary?.let { append(' '); append(it.lowercase()) }
            memory.tagsJson?.let { append(' '); append(it.lowercase()) }
        }
        val hits = keywords.count { hay.contains(it) }
        return (hits.toFloat() / keywords.size).coerceIn(0f, 1f)
    }

    private fun lexicalSegmentScore(memory: MemoryEntity, segment: SegmentEntity, keywords: List<String>): Float {
        if (keywords.isEmpty()) return 0f
        val hay = "${memory.title} ${segment.text}".lowercase()
        val hits = keywords.count { hay.contains(it) }
        return (hits.toFloat() / keywords.size).coerceIn(0f, 1f)
    }

    companion object {
        private const val TAG = "SemanticSearch"
    }
}
