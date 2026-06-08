package ai.recallai.core.rag

import ai.recallai.core.store.entity.MemoryEntity
import ai.recallai.core.store.entity.SegmentEntity

object MemoryEmbedText {
    fun build(memory: MemoryEntity, segments: List<SegmentEntity>): String {
        val transcript = segments.joinToString(" ") { it.text.trim() }.trim()
        val tags = memory.tagsJson
            ?.trim()
            ?.removeSurrounding("[", "]")
            ?.split(",")
            ?.map { it.trim().removeSurrounding("\"") }
            ?.filter { it.isNotEmpty() }
            ?.joinToString(", ")
            .orEmpty()
        val parts = listOfNotNull(
            memory.title.takeIf { it.isNotBlank() }?.let { "Title: $it" },
            memory.summary?.takeIf { it.isNotBlank() }?.let { "Summary: ${it.take(800)}" },
            tags.takeIf { it.isNotBlank() }?.let { "Tags: $it" },
            transcript.takeIf { it.isNotBlank() }?.let { "Transcript: ${it.take(2000)}" },
        )
        return parts.joinToString("\n").ifBlank { transcript.take(2000) }
    }
}
