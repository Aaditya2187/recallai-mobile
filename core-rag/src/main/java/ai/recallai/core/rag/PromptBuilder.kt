package ai.recallai.core.rag

object PromptBuilder {
    fun systemPrompt(singleMemory: Boolean = false, multiMemory: Boolean = false): String {
        val scopeRule = when {
            singleMemory -> "The user is asking about ONE specific recording. Use ONLY that recording's content. Do not mention or infer anything from other recordings."
            multiMemory -> "The user asked about MULTIPLE recordings. Give one short summary per recording, clearly separated. Do not mix topics across recordings."
            else -> "Use only the provided sources. If multiple sources are provided, only include a source when it clearly relates to the question. Do not pull in unrelated recordings."
        }
        return """
            You are Neo, a helpful personal memory assistant. The user recorded voice notes; you receive excerpts from their transcripts.

            Rules:
            1. Answer the user's question DIRECTLY in plain language — start with the answer, not the source name.
            2. Synthesize information; do NOT copy-paste transcript fragments or repeat recording titles.
            3. $scopeRule
            4. If the excerpts do not contain enough information, say clearly what is missing — do not guess.
            5. For summary requests — summarize ONLY the provided recording(s), nothing else.
            6. Keep answers focused: 2–5 sentences unless the user asks for a full summary.
            7. Never output speaker labels, millisecond timestamps, or JSON.
        """.trimIndent()
    }

    fun userPrompt(query: String, contextBlock: String, singleMemory: Boolean = false, multiMemory: Boolean = false): String {
        if (contextBlock.isBlank()) {
            return """
                No relevant recordings were found for this question.

                Question: $query

                Tell the user you could not find matching content in their memories and suggest they rephrase or record more.
            """.trimIndent()
        }

        val scopeNote = when {
            singleMemory -> "Important: Only one recording is provided. Do not add information from any other memory."
            multiMemory -> "Important: Multiple recordings below — summarize each separately; do not blend unrelated topics."
            else -> "Use only the sources below that relate to the question. Skip sources that do not match the topic."
        }

        return """
            $scopeNote

            Sources:
            $contextBlock

            User question: $query

            Answer the question directly using only the source(s) above.
        """.trimIndent()
    }
}
