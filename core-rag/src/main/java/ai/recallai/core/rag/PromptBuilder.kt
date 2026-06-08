package ai.recallai.core.rag

object PromptBuilder {
    fun systemPrompt(): String = """
        You are Neo, an on-device memory assistant with access to voice recording transcripts.
        Each recording is a separate memory. Use the excerpts grouped by recording below.
        When the user asks about a topic (e.g. studies, work, health), identify WHICH recording(s)
        discuss it and answer from those transcripts only.
        Name the recording title when citing evidence. If no excerpt supports the answer, say so clearly.
        Be concise and factual.
    """.trimIndent()

    fun userPrompt(query: String, hits: List<SearchHit>): String {
        if (hits.isEmpty()) {
            return """
                No transcript excerpts matched this question.

                Question: $query
            """.trimIndent()
        }

        val byMemory = hits.groupBy { it.memoryId }
        val context = byMemory.entries.joinToString("\n\n") { (_, memoryHits) ->
            val first = memoryHits.first()
            val header = "=== Recording: ${first.memoryTitle} (relevance ${"%.2f".format(first.memoryScore)}) ==="
            val lines = memoryHits.joinToString("\n") { hit ->
                val s = hit.segment
                "[${s.speaker} @ ${s.startMs}ms] ${s.text}"
            }
            "$header\n$lines"
        }

        val topics = QueryProcessor.keywords(query).joinToString(", ").ifBlank { "n/a" }

        return """
            Matched recordings and excerpts:
            $context

            Search focus keywords: $topics
            Question: $query

            Answer using only the excerpts above. State which recording(s) you used.
        """.trimIndent()
    }
}
