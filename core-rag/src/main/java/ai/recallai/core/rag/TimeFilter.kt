package ai.recallai.core.rag

import java.util.Calendar

/**
 * Optional created_at filter for explicit time phrases (semantic search stays primary).
 */
object TimeFilter {
    fun memoryIdsForPhrase(query: String, allCreatedAt: List<Pair<String, Long>>): List<String>? {
        if (allCreatedAt.isEmpty()) return null
        val q = query.lowercase()

        if (listOf("last recording", "latest recording", "most recent", "last memory", "latest memory")
                .any { it in q }
        ) {
            val latest = allCreatedAt.maxByOrNull { it.second } ?: return null
            return listOf(latest.first)
        }

        val cal = Calendar.getInstance()
        val end = cal.timeInMillis
        val start = when {
            "yesterday" in q -> {
                cal.add(Calendar.DAY_OF_YEAR, -1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            "today" in q -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            "this week" in q || "past week" in q -> {
                cal.add(Calendar.DAY_OF_YEAR, -7)
                cal.timeInMillis
            }
            else -> return null
        }
        val ids = allCreatedAt.filter { (_, ts) -> ts in start..end }.map { it.first }
        return ids.takeIf { it.isNotEmpty() }
    }
}
