package ai.recallai.core.rag

/**
 * Offline descriptive title from transcript — no LLM. Runs at ingest.
 */
object MemoryTitleGenerator {
    private val FILLER_PREFIXES = listOf(
        "so ", "um ", "uh ", "well ", "okay ", "ok ", "like ", "yeah ", "and ",
        "i was ", "i'm ", "im ", "i am ", "today i ", "so today ", "you know ",
        "let me ", "this is ", "it's ", "its ",
    )

    private val GENERIC_KEYWORDS = setOf(
        "today", "tomorrow", "yesterday", "thing", "things", "going", "really",
        "just", "kind", "sort", "something", "anything", "maybe", "actually",
        "right", "mean", "guess", "think", "know", "want", "need", "said",
        "talking", "talk", "remember", "recording", "voice", "memo", "little",
        "bit", "lot", "time", "times", "way", "back", "still", "even",
    )

    fun fromTranscript(transcript: String, fallback: String): String {
        val cleaned = transcript.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isBlank()) return fallback

        val topicTitle = titleFromTopics(cleaned)
        val sentenceTitle = pickBestSentence(cleaned)

        val candidate = when {
            topicTitle != null && !looksLikeTranscriptCopy(topicTitle, cleaned) -> topicTitle
            sentenceTitle != null && !looksLikeTranscriptCopy(sentenceTitle, cleaned) -> sentenceTitle
            topicTitle != null -> topicTitle
            else -> fallback
        }

        return candidate.trim().ifBlank { fallback }
    }

    /** Build a short label from the main topics in the transcript. */
    private fun titleFromTopics(transcript: String): String? {
        val tags = MemoryTagGenerator.fromTranscript(transcript, maxTags = 5)
            .map { it.trim() }
            .filter { it.length >= 3 }
            .filter { it.lowercase() !in GENERIC_KEYWORDS }
            .distinctBy { it.lowercase() }

        if (tags.isEmpty()) return null

        val top = tags.take(3)
        return when (top.size) {
            1 -> {
                val word = top[0]
                if (word.length >= 6) word else "${word} ${contextSuffix(transcript)}"
            }
            2 -> "${top[0]} & ${top[1]}"
            else -> top.joinToString(" · ")
        }.take(56).trim()
    }

    private fun contextSuffix(transcript: String): String {
        val lower = transcript.lowercase()
        return when {
            lower.contains("exam") || lower.contains("study") || lower.contains("class") ||
                lower.contains("lecture") || lower.contains("homework") -> "Studies"
            lower.contains("project") || lower.contains("build") || lower.contains("app") ||
                lower.contains("code") || lower.contains("android") -> "Project"
            lower.contains("meeting") || lower.contains("client") || lower.contains("deadline") -> "Work"
            lower.contains("plan") || lower.contains("goal") || lower.contains("schedule") -> "Planning"
            lower.contains("idea") || lower.contains("thought") -> "Ideas"
            else -> "Notes"
        }
    }

    /** Prefer a short substantive phrase, not the rambling opening line. */
    private fun pickBestSentence(text: String): String? {
        val candidates = text.split(Regex("[.!?]+"))
            .map { stripFiller(it.trim()) }
            .filter { it.length in 8..52 }
            .filter { !looksLikeRawOpening(it) }
            .map { sentence -> sentence to scoreSentence(sentence) }
            .filter { it.second >= 3 }
            .sortedByDescending { it.second }

        val best = candidates.firstOrNull()?.first ?: return null
        return capitalize(compressToTitlePhrase(best))
    }

    private fun looksLikeRawOpening(s: String): Boolean {
        val lower = s.lowercase()
        if (FILLER_PREFIXES.any { lower.startsWith(it) }) return true
        val words = lower.split(' ').filter { it.isNotBlank() }
        if (words.size > 9) return true
        val fillerCount = words.count { it in setOf("i", "im", "my", "me", "we", "our", "um", "uh", "like", "just") }
        return fillerCount >= 3
    }

    private fun looksLikeTranscriptCopy(title: String, transcript: String): Boolean {
        val titleNorm = title.lowercase().replace(Regex("[^a-z0-9\\s]"), "").trim()
        val openNorm = transcript.lowercase().replace(Regex("[^a-z0-9\\s]"), "").trim()
        if (titleNorm.length < 12) return false
        val prefix = titleNorm.take(24)
        if (!openNorm.startsWith(prefix.take(18))) return false
        return title.split(' ').size >= 7
    }

    private fun scoreSentence(s: String): Int {
        val words = s.lowercase()
            .replace(Regex("[^a-z0-9\\s'-]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 3 }

        if (words.isEmpty()) return 0

        val contentWords = words.count { it !in GENERIC_KEYWORDS }
        val fillerPenalty = words.count { it in setOf("i", "im", "my", "me", "we", "our", "um", "uh") }
        val lengthBonus = when (s.length) {
            in 12..40 -> 3
            in 41..52 -> 1
            else -> 0
        }
        return contentWords + lengthBonus - fillerPenalty
    }

    private fun compressToTitlePhrase(s: String): String {
        val words = s.split(' ').filter { it.isNotBlank() }
        return if (words.size <= 6) s else words.take(6).joinToString(" ")
    }

    private fun stripFiller(s: String): String {
        var result = s
        repeat(4) {
            val lower = result.lowercase()
            val prefix = FILLER_PREFIXES.firstOrNull { lower.startsWith(it) } ?: return@repeat
            result = result.substring(prefix.length).trim()
        }
        return result
    }

    private fun capitalize(s: String): String {
        if (s.isEmpty()) return s
        return s.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
}
