package ai.recallai

object ErrorFormatter {
    fun summary(throwable: Throwable): String {
        val parts = mutableListOf<String>()
        var current: Throwable? = throwable
        var depth = 0
        while (current != null && depth < 4) {
            val msg = current.message?.trim().orEmpty()
            val label = current.javaClass.simpleName
            when {
                msg.isNotBlank() && msg != current.javaClass.name -> parts.add("$label: $msg")
                label.isNotBlank() -> parts.add(label)
            }
            current = current.cause
            depth++
        }
        return parts.distinct().joinToString(" → ").ifBlank { throwable.javaClass.simpleName }
    }
}
