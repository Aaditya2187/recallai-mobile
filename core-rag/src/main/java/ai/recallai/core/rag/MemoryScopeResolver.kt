package ai.recallai.core.rag

import ai.recallai.core.store.RecallDatabase
import ai.recallai.core.store.entity.MemoryEntity

/**
 * Decides whether Ask Neo should search all memories or stay on one recording.
 */
data class MemoryScope(
    val memoryIds: List<String>?,
    val singleMemory: Boolean,
    val primaryMemoryId: String? = memoryIds?.singleOrNull(),
)

object MemoryScopeResolver {
    private val SINGLE_MEMORY_PHRASES = listOf(
        "summarize my", "summary of my", "summarize the", "summary of the",
        "recap my", "recap the", "what did i talk about in", "what did i say in",
        "what was discussed in", "in my recording", "in that recording", "in this recording",
        "that memory", "this memory", "the recording titled", "recording titled",
        "memory titled", "my recording about", "the one where i",
    )

    private val MULTI_MEMORY_PHRASES = listOf(
        "all my recordings", "all recordings", "every recording", "each recording",
        "all my memories", "all memories", "every memory", "each memory",
        "all of today", "recordings today", "memories today", "everything today",
        "summarize all", "summary of all", "recap all",
    )

    fun resolve(query: String, memories: List<MemoryEntity>, timeFilterIds: List<String>?): MemoryScope {
        if (memories.isEmpty()) return MemoryScope(null, singleMemory = false)

        if (timeFilterIds?.size == 1) {
            return MemoryScope(timeFilterIds, singleMemory = true)
        }

        findByQuotedTitle(query, memories)?.let { id ->
            return MemoryScope(listOf(id), singleMemory = true)
        }

        findByTitledPhrase(query, memories)?.let { id ->
            return MemoryScope(listOf(id), singleMemory = true)
        }

        findByUniqueTitleOverlap(query, memories)?.let { id ->
            return MemoryScope(listOf(id), singleMemory = true)
        }

        if (looksLikeSingleMemoryQuestion(query) && !looksLikeMultiMemoryQuestion(query) &&
            timeFilterIds != null && timeFilterIds.size <= 2
        ) {
            return MemoryScope(timeFilterIds, singleMemory = true)
        }

        return MemoryScope(timeFilterIds, singleMemory = false)
    }

    /** Drop recordings whose title/summary/tags don't relate to topic keywords. */
    suspend fun filterByTopicKeywords(
        ranks: List<MemoryRank>,
        memories: List<MemoryEntity>,
        keywords: List<String>,
        db: RecallDatabase,
    ): List<MemoryRank> {
        if (keywords.isEmpty() || ranks.isEmpty()) return ranks
        val topicWords = keywords.filter { it.length >= 4 }
        if (topicWords.isEmpty()) return ranks

        val matched = ranks.filter { rank ->
            val memory = memories.find { it.id == rank.memoryId } ?: return@filter false
            val inMeta = topicWords.any { word ->
                memory.title.lowercase().contains(word) ||
                    memory.summary?.lowercase()?.contains(word) == true ||
                    memory.tagsJson?.lowercase()?.contains(word) == true
            }
            if (inMeta) return@filter true
            val text = db.segmentDao().byMemory(rank.memoryId).joinToString(" ").lowercase()
            topicWords.any { text.contains(it) } || rank.score >= 0.42f
        }
        return matched.ifEmpty { listOf(ranks.first()) }
    }

    /** After semantic ranking — keep only the clear winner when scores diverge. */
    fun tightenByScoreGap(
        ranks: List<MemoryRank>,
        query: String,
        singleMemoryHint: Boolean,
    ): MemoryScope {
        if (ranks.isEmpty()) return MemoryScope(null, singleMemory = false)
        if (ranks.size == 1) {
            return MemoryScope(listOf(ranks.first().memoryId), singleMemory = true)
        }

        val top = ranks[0]
        val second = ranks[1]
        val gap = top.score - second.score

        val forceSingle = !looksLikeMultiMemoryQuestion(query) && (
            singleMemoryHint ||
                (looksLikeSingleMemoryQuestion(query) && !looksLikeMultiMemoryQuestion(query)) ||
                gap >= 0.18f ||
                (top.score >= 0.40f && gap >= 0.10f)
            )

        if (forceSingle && top.score >= 0.20f) {
            return MemoryScope(listOf(top.memoryId), singleMemory = true)
        }

        // Drop weak tail — only keep memories within 0.12 of top score
        val kept = ranks.filter { top.score - it.score <= 0.12f && it.score >= 0.15f }
        return MemoryScope(
            memoryIds = kept.map { it.memoryId }.ifEmpty { listOf(top.memoryId) },
            singleMemory = kept.size == 1,
        )
    }

    private fun looksLikeSingleMemoryQuestion(query: String): Boolean {
        val q = query.lowercase()
        if (looksLikeMultiMemoryQuestion(query)) return false
        return SINGLE_MEMORY_PHRASES.any { it in q }
    }

    fun looksLikeMultiMemoryQuestion(query: String): Boolean {
        val q = query.lowercase()
        return MULTI_MEMORY_PHRASES.any { it in q }
    }

    private fun findByQuotedTitle(query: String, memories: List<MemoryEntity>): String? {
        val quoted = Regex("\"([^\"]+)\"").findAll(query).map { it.groupValues[1].trim() }.toList()
        for (text in quoted) {
            if (text.length < 3) continue
            matchTitle(text, memories)?.let { return it }
        }
        return null
    }

    private fun findByTitledPhrase(query: String, memories: List<MemoryEntity>): String? {
        val patterns = listOf(
            Regex("(?:recording|memory)\\s+titled\\s+[\"']?([^\"'?]+)", RegexOption.IGNORE_CASE),
            Regex("titled\\s+[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE),
        )
        for (pattern in patterns) {
            pattern.find(query)?.groupValues?.getOrNull(1)?.trim()?.let { title ->
                if (title.length >= 3) matchTitle(title, memories)?.let { return it }
            }
        }
        return null
    }

    private fun findByUniqueTitleOverlap(query: String, memories: List<MemoryEntity>): String? {
        val q = query.lowercase()
        val scored = memories.mapNotNull { memory ->
            val titleWords = memory.title.lowercase()
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .split(Regex("\\s+"))
                .filter { it.length >= 3 }
            if (titleWords.isEmpty()) return@mapNotNull null
            val overlap = titleWords.count { word -> q.contains(word) }
            val ratio = overlap.toFloat() / titleWords.size
            if (ratio >= 0.55f) memory.id to ratio else null
        }
        if (scored.isEmpty()) return null
        val best = scored.maxBy { it.second }
        val runners = scored.filter { it.first != best.first }
        if (runners.isEmpty()) return best.first
        val second = runners.maxBy { it.second }
        return if (best.second - second.second >= 0.25f) best.first else null
    }

    private fun matchTitle(needle: String, memories: List<MemoryEntity>): String? {
        val n = needle.lowercase().trim()
        memories.find { it.title.equals(needle, ignoreCase = true) }?.let { return it.id }
        memories.find { it.title.lowercase().contains(n) }?.let { return it.id }
        memories.find { n.contains(it.title.lowercase()) && it.title.length >= 8 }?.let { return it.id }
        return null
    }
}

/** Exposed for score-gap tightening in semantic search. */
data class MemoryRank(
    val memoryId: String,
    val title: String,
    val score: Float,
)
