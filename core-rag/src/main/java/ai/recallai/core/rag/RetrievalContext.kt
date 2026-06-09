package ai.recallai.core.rag

import ai.recallai.core.store.RecallDatabase
import ai.recallai.core.store.entity.SegmentEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Builds readable context for Ask Neo — expanded excerpts, not raw tiny Whisper chunks.
 */
class RetrievalContext(private val db: RecallDatabase) {
    suspend fun build(hits: List<SearchHit>, query: String, scope: MemoryScope): String {
        if (hits.isEmpty() && scope.primaryMemoryId == null) return ""

        val memoryIds = when {
            scope.singleMemory && scope.primaryMemoryId != null -> listOf(scope.primaryMemoryId)
            hits.isNotEmpty() -> hits.map { it.memoryId }.distinct()
            else -> emptyList()
        }

        if (memoryIds.size == 1) {
            return buildSingleMemoryContext(
                memoryId = memoryIds.first(),
                hits = hits.filter { it.memoryId == memoryIds.first() },
                summarizeIntent = QueryProcessor.looksLikeSummaryQuery(query),
            )
        }

        return memoryIds.mapIndexed { index, memoryId ->
            buildMemoryBlock(memoryId, hits.filter { it.memoryId == memoryId }, index + 1)
        }.filter { it.isNotBlank() }.joinToString("\n\n")
    }

    private suspend fun buildSingleMemoryContext(
        memoryId: String,
        hits: List<SearchHit>,
        summarizeIntent: Boolean,
    ): String {
        val memory = db.memoryDao().getById(memoryId) ?: return ""
        val segments = db.segmentDao().byMemory(memoryId)
        val date = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date(memory.createdAt))
        val tags = formatTags(memory.tagsJson)
        val fullTranscript = segments.joinToString(" ") { it.text.trim() }
            .replace(Regex("\\s+"), " ")
            .trim()

        return buildString {
            append("--- Single recording (answer ONLY from this source) ---\n")
            append("Title: ${memory.title}\n")
            append("Recorded: $date\n")
            if (tags.isNotBlank()) append("Topics: $tags\n")
            memory.summary?.trim()?.take(800)?.let { summary ->
                if (summary.isNotBlank()) {
                    append("\nAI summary:\n$summary\n")
                }
            }
            if (summarizeIntent && fullTranscript.isNotBlank()) {
                append("\nFull transcript:\n${fullTranscript.take(3500)}\n")
            } else {
                val excerpt = buildExcerpt(hits, segments).ifBlank { fullTranscript.take(2000) }
                append("\nRelevant transcript:\n$excerpt\n")
            }
        }
    }

    private suspend fun buildMemoryBlock(memoryId: String, hits: List<SearchHit>, index: Int): String {
        val memory = db.memoryDao().getById(memoryId) ?: return ""
        val segments = db.segmentDao().byMemory(memoryId)
        val excerpt = buildExcerpt(hits, segments)
        val date = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date(memory.createdAt))
        val tags = formatTags(memory.tagsJson)

        return buildString {
            append("--- Source $index ---\n")
            append("Title: ${memory.title}\n")
            append("Recorded: $date\n")
            if (tags.isNotBlank()) append("Topics: $tags\n")
            memory.summary?.trim()?.take(400)?.let { summary ->
                if (summary.isNotBlank()) append("AI summary: $summary\n")
            }
            append("Transcript excerpt:\n$excerpt")
        }
    }

    private fun formatTags(tagsJson: String?): String =
        tagsJson?.trim()?.removeSurrounding("[", "]")
            ?.split(",")
            ?.map { it.trim().removeSurrounding("\"") }
            ?.filter { it.isNotBlank() }
            ?.joinToString(", ")
            .orEmpty()

    private fun buildExcerpt(hits: List<SearchHit>, allSegments: List<SegmentEntity>): String {
        if (allSegments.isEmpty()) return hits.joinToString(" ") { it.segment.text.trim() }

        val hitIds = hits.map { it.segment.id }.toSet()
        val hitIndices = allSegments.mapIndexedNotNull { i, seg ->
            if (seg.id in hitIds) i else null
        }.toSet()

        if (hitIndices.isEmpty()) {
            return allSegments.joinToString(" ") { it.text.trim() }.take(1500)
        }

        val expanded = mutableSetOf<Int>()
        for (i in hitIndices) {
            for (j in maxOf(0, i - 3)..minOf(allSegments.lastIndex, i + 3)) {
                expanded.add(j)
            }
        }

        return expanded.sorted()
            .map { allSegments[it].text.trim() }
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
