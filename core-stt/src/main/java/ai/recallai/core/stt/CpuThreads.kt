package ai.recallai.core.stt

object CpuThreads {
    /** Use most big cores on modern phones (e.g. S24 FE) without oversubscribing. */
    fun forWhisper(): Int = Runtime.getRuntime().availableProcessors().coerceIn(4, 8)

    fun forOnnx(): Int = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
}
