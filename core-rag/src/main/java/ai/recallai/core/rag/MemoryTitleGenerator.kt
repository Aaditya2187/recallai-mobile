package ai.recallai.core.rag

/**
 * Offline title from transcript — no LLM. Runs at ingest so memories are easy to find.
 */
object MemoryTitleGenerator {
    private val FILLER_PREFIXES = listOf(
        "so ", "um ", "uh ", "well ", "okay ", "ok ", "like ", "yeah ", "and ",
    )

    fun fromTranscript(transcript: String, fallback: String): String {
        val cleaned = transcript.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isBlank()) return fallback

        val sentence = firstSentence(cleaned)
        if (sentence != null && sentence.length in 12..72) {
            return capitalize(sentence)
        }

        val words = cleaned.split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return fallback

        val phrase = words.take(8).joinToString(" ")
        return capitalize(phrase.take(72).trim())
    }

    private fun firstSentence(text: String): String? {
        val match = Regex("^(.{12,72}?)[.!?](?:\\s|$)").find(text) ?: return null
        var s = match.groupValues[1].trim()
        for (prefix in FILLER_PREFIXES) {
            if (s.lowercase().startsWith(prefix)) {
                s = s.substring(prefix.length).trim()
            }
        }
        return s.takeIf { it.length >= 8 }
    }

    private fun capitalize(s: String): String {
        if (s.isEmpty()) return s
        return s.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
}
