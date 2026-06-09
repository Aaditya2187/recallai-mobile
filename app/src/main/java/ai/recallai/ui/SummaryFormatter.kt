package ai.recallai.ui

data class SummarySection(val heading: String, val items: List<String>, val paragraphs: List<String>)

object SummaryFormatter {
    private val knownHeaders = setOf(
        "conversation overview", "objectives", "key topics discussed", "key topics",
        "action items", "decisions made", "one-line takeaway", "takeaway", "high-level summary",
    )

    fun parse(raw: String?): List<SummarySection> {
        if (raw.isNullOrBlank() || raw == "No summary generated yet") return emptyList()
        val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val sections = mutableListOf<SummarySection>()
        var current: SummarySection? = null

        fun flush() {
            current?.let { sections.add(it) }
            current = null
        }

        for (line in lines) {
            val lower = line.lowercase().replace(":", "")
            if (knownHeaders.contains(lower) || (line.endsWith(":") && line.length < 60)) {
                flush()
                current = SummarySection(line.removeSuffix(":"), emptyList(), emptyList())
            } else if (line.startsWith("-") || line.startsWith("•")) {
                if (current == null) current = SummarySection("Overview", emptyList(), emptyList())
                val item = line.removePrefix("-").removePrefix("•").trim()
                if (item.isNotEmpty() && item.lowercase() != "none") {
                    current = current!!.copy(items = current!!.items + item)
                }
            } else {
                if (current == null) current = SummarySection("Overview", emptyList(), emptyList())
                current = current!!.copy(paragraphs = current!!.paragraphs + line)
            }
        }
        flush()
        if (sections.isEmpty()) return listOf(SummarySection("Summary", emptyList(), listOf(raw)))
        return sections
    }
}
