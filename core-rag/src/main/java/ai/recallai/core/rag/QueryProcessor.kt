package ai.recallai.core.rag

/**
 * Expands user questions into semantic search variants and keyword hints.
 */
object QueryProcessor {
    private val STOP_WORDS = setOf(
        "a", "an", "the", "and", "or", "but", "if", "to", "of", "in", "on", "at", "for", "with",
        "is", "are", "was", "were", "be", "been", "being", "do", "does", "did", "have", "has", "had",
        "i", "me", "my", "we", "our", "you", "your", "he", "she", "they", "them", "it", "its",
        "what", "when", "where", "who", "whom", "why", "how", "which", "that", "this", "those", "these",
        "about", "regarding", "discuss", "discussed", "discussion", "talk", "talked", "talking", "say", "said",
        "tell", "told", "mention", "mentioned", "remember", "recall", "recording", "recorded", "memory", "memories",
    )

    fun expandedQueries(query: String): List<String> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return emptyList()
        val variants = linkedSetOf(trimmed)
        extractTopic(trimmed)?.let { variants.add(it) }
        val keywords = keywords(trimmed)
        if (keywords.size >= 2) variants.add(keywords.joinToString(" "))
        if (keywords.size == 1) variants.add(keywords.first())
        return variants.toList()
    }

    fun extractTopic(query: String): String? {
        val lower = query.lowercase()
        val markers = listOf(
            "about ", "regarding ", "on the topic of ", "related to ",
            "discussed ", "discuss ", "talked about ", "talk about ", "mentioned ",
        )
        for (marker in markers) {
            val idx = lower.indexOf(marker)
            if (idx >= 0) {
                val topic = query.substring(idx + marker.length).trim()
                    .removeSuffix("?")
                    .trim()
                if (topic.length >= 3) return topic
            }
        }
        return null
    }

    fun keywords(query: String): List<String> {
        return query.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 3 && it !in STOP_WORDS }
            .distinct()
    }

    fun looksLikeSummaryQuery(query: String): Boolean {
        val q = query.lowercase()
        return listOf(
            "summarize", "summary", "recap", "overview", "main points",
            "what did i talk about", "what did i say", "what was discussed",
        ).any { it in q }
    }

    fun averageVectors(vectors: List<FloatArray>): FloatArray {
        if (vectors.isEmpty()) return FloatArray(0)
        if (vectors.size == 1) return vectors.first()
        val dim = vectors.first().size
        val out = FloatArray(dim)
        for (v in vectors) {
            for (i in 0 until dim) out[i] += v[i]
        }
        val n = vectors.size.toFloat()
        for (i in out.indices) out[i] /= n
        normalize(out)
        return out
    }

    private fun normalize(v: FloatArray) {
        var sum = 0f
        for (x in v) sum += x * x
        val n = kotlin.math.sqrt(sum)
        if (n > 0f) for (i in v.indices) v[i] /= n
    }
}
