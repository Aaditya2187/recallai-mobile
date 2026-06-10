package ai.recallai.core.llm

import ai.recallai.core.store.RecallDatabase
import android.util.Log
import org.json.JSONArray

/**
 * Post-ingest enrichment: LEAP-generated title, structured summary, and tags.
 */
class MemoryEnricher(
    private val llm: LlmEngine,
    private val db: RecallDatabase,
) {
    /** Short LEAP call — title only (used after ingest when model is available). */
    suspend fun generateTitleOnly(memoryId: String): Boolean {
        val rows = db.segmentDao().byMemory(memoryId)
        val transcript = rows.joinToString(" ") { it.text.trim() }
        if (transcript.isBlank()) return false

        llm.ensureLoaded()

        val system = """
            Name this voice memo. Reply with ONLY a short descriptive title (3–6 words).
            Use the main topic, not the opening phrase. No quotes. No punctuation at the end.
        """.trimIndent()

        val raw = buildString {
            llm.generate(system, "Transcript:\n${transcript.take(3500)}").collect { append(it) }
        }.trim()
            .lines()
            .firstOrNull()
            ?.trim()
            ?.removePrefix("TITLE:")
            ?.trim()
            ?.removeSurrounding("\"")
            ?.removeSurrounding("'")
            ?.take(80)
            ?: return false

        if (raw.length < 3 || raw.contains('\n')) return false

        db.memoryDao().updateTitle(memoryId, raw)
        Log.i(TAG, "Title-only enrichment for $memoryId → \"$raw\"")
        return true
    }

    suspend fun enrich(memoryId: String) {
        val rows = db.segmentDao().byMemory(memoryId)
        val transcript = rows.joinToString(" ") { it.text.trim() }
        if (transcript.isBlank()) return

        llm.ensureLoaded()

        val system = """
            Analyze this voice transcript. Reply in plain text only (no markdown).

            TITLE: <short descriptive title, max 6 words>

            TAGS: ["topic1","topic2"]

            SUMMARY:
            Conversation Overview:
            <2-3 sentences on what was discussed>

            Key Topics:
            - <topic>

            Action Items:
            - <item or None>

            Takeaway:
            <one sentence>

            Use real topic words from the transcript for TAGS. Never write tag1, tag2, or placeholders.
        """.trimIndent()

        val raw = buildString {
            llm.generate(system, "Transcript:\n${transcript.take(4000)}").collect { append(it) }
        }.trim()
        if (raw.isBlank()) {
            Log.w(TAG, "LEAP returned empty enrichment for $memoryId")
            return
        }

        val memory = db.memoryDao().getById(memoryId)
        val title = parseField(raw, "TITLE")
            ?.lines()?.firstOrNull()?.trim()?.take(80)?.ifBlank { null }
            ?: memory?.title
            ?: return

        val parsedTags = parseTagsJson(parseField(raw, "TAGS"))
        val tagsJson = parsedTags ?: memory?.tagsJson
        val summary = extractSummary(raw)

        if (summary.isNullOrBlank()) {
            Log.w(TAG, "Could not parse summary for $memoryId; storing raw response")
        }

        db.memoryDao().updateEnrichment(
            id = memoryId,
            title = title,
            summary = summary ?: raw.take(2000),
            sessionType = "voice",
            tagsJson = tagsJson,
        )
        Log.i(TAG, "Enriched memory $memoryId title=\"$title\" summaryLen=${summary?.length ?: raw.length}")
    }

    private fun extractSummary(raw: String): String? {
        parseField(raw, "SUMMARY")?.trim()?.takeIf { it.length > 20 }?.let { return it }

        val marker = Regex("SUMMARY\\s*:", RegexOption.IGNORE_CASE)
        val match = marker.find(raw) ?: return null
        val body = raw.substring(match.range.last + 1).trim()
        return body.takeIf { it.length > 20 }
    }

    private fun parseField(raw: String, key: String): String? {
        val marker = "$key:"
        val start = raw.indexOf(marker, ignoreCase = true)
        if (start < 0) return null
        val after = raw.substring(start + marker.length).trimStart()
        val nextKeys = listOf("TITLE:", "TAGS:", "SUMMARY:")
            .filter { !it.equals(marker, ignoreCase = true) }
            .map { it.lowercase() }
        val end = nextKeys.map { after.lowercase().indexOf(it) }
            .filter { it > 0 }
            .minOrNull()
        return if (end != null) after.substring(0, end).trim() else after.trim()
    }

    private fun parseTagsJson(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val start = raw.indexOf('[')
        val end = raw.lastIndexOf(']')
        if (start < 0 || end <= start) return null
        return try {
            val arr = JSONArray(raw.substring(start, end + 1))
            val tags = buildList {
                for (i in 0 until arr.length()) {
                    val tag = arr.optString(i).trim()
                    if (tag.isNotBlank() && !isPlaceholderTag(tag)) {
                        add(tag)
                    }
                }
            }
            if (tags.isEmpty()) null else JSONArray(tags).toString()
        } catch (_: Exception) {
            null
        }
    }

    private fun isPlaceholderTag(tag: String): Boolean =
        tag.trim().matches(Regex("^tag\\d*$", RegexOption.IGNORE_CASE))

    companion object {
        private const val TAG = "MemoryEnricher"
    }
}
