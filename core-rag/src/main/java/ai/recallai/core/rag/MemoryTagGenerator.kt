package ai.recallai.core.rag

/**
 * Offline topic tags from transcript — no LLM. Runs at ingest so memories are searchable immediately.
 */
object MemoryTagGenerator {
    private val STOP = setOf(
        "the", "a", "an", "and", "or", "but", "in", "on", "at", "to", "for", "of", "is", "it",
        "that", "this", "was", "were", "are", "be", "been", "being", "have", "has", "had", "do",
        "does", "did", "will", "would", "could", "should", "may", "might", "can", "not", "no",
        "yes", "so", "just", "like", "um", "uh", "yeah", "okay", "ok", "well", "then", "there",
        "here", "they", "them", "their", "we", "our", "you", "your", "he", "she", "his", "her",
        "my", "me", "i", "im", "ive", "dont", "didnt", "thats", "its", "about", "with", "from",
        "what", "when", "where", "who", "how", "why", "all", "also", "very", "really", "some",
        "going", "think", "know", "want", "need", "got", "get", "one", "two", "thing", "things",
    )

    private val PLACEHOLDER = Regex("^tag\\d*$", RegexOption.IGNORE_CASE)

    fun fromTranscript(transcript: String, maxTags: Int = 4): List<String> {
        val words = transcript.lowercase()
            .replace(Regex("[^a-z0-9\\s'-]"), " ")
            .split(Regex("\\s+"))
            .map { it.trim('\'') }
            .filter { it.length >= 3 && it !in STOP && !isPlaceholder(it) }

        if (words.isEmpty()) return emptyList()

        val ranked = words
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { -it.key.length })
            .map { it.key }

        return ranked
            .take(maxTags)
            .map { word -> word.replaceFirstChar { c -> c.titlecase() } }
    }

    fun toJson(tags: List<String>): String? {
        val clean = tags.filter { it.isNotBlank() && !isPlaceholder(it) }
        if (clean.isEmpty()) return null
        return clean.joinToString(separator = ",", prefix = "[", postfix = "]") { "\"$it\"" }
    }

    fun isPlaceholder(tag: String): Boolean = PLACEHOLDER.matches(tag.trim())
}
