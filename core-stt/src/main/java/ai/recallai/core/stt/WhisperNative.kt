package ai.recallai.core.stt

object WhisperNative {
    init {
        System.loadLibrary("recallai_whisper")
    }

    external fun initContext(modelPath: String): Long
    external fun freeContext(contextPtr: Long)
    external fun fullTranscribe(contextPtr: Long, numThreads: Int, audioData: FloatArray): Boolean
    external fun getSegmentCount(contextPtr: Long): Int
    external fun getSegmentText(contextPtr: Long, index: Int): String
    external fun getSegmentStartMs(contextPtr: Long, index: Int): Long
    external fun getSegmentEndMs(contextPtr: Long, index: Int): Long
    external fun getSystemInfo(): String
}
