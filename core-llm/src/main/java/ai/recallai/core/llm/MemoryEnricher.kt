package ai.recallai.core.llm



import ai.recallai.core.store.RecallDatabase

import org.json.JSONArray



/**

 * Post-ingest enrichment: LEAP-generated title, structured summary, and tags.

 */

class MemoryEnricher(

    private val llm: LlmEngine,

    private val db: RecallDatabase,

) {

    suspend fun enrich(memoryId: String) {

        val rows = db.segmentDao().byMemory(memoryId)

        val transcript = rows.joinToString("\n") { it.text }

        if (transcript.isBlank()) return

        llm.ensureLoaded()



        val system = """

            You analyze voice transcripts. Reply in exactly this format (plain text, no markdown):

            TITLE: <max 6 words>

            TAGS: ["tag1","tag2","tag3"]

            SUMMARY:

            Conversation Overview:

            <one short paragraph>

            Key Topics Discussed:

            - topic

            Action Items:

            - item or None

            Decisions Made:

            - decision or None

            One-Line Takeaway:

            <one sentence>

        """.trimIndent()

        val raw = buildString {

            llm.generate(system, "Transcript:\n${transcript.take(4000)}").collect { append(it) }

        }.trim()

        if (raw.isBlank()) return



        val title = parseField(raw, "TITLE")

            ?.lines()?.firstOrNull()?.take(80)?.ifBlank { null }

            ?: db.memoryDao().getById(memoryId)?.title

            ?: return

        val tagsJson = parseTagsJson(parseField(raw, "TAGS"))

        val summary = parseField(raw, "SUMMARY")?.ifBlank { null }



        db.memoryDao().updateEnrichment(

            id = memoryId,

            title = title,

            summary = summary,

            sessionType = "voice",

            tagsJson = tagsJson,

        )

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

            if (arr.length() == 0) null else arr.toString()

        } catch (_: Exception) {

            null

        }

    }

}


