package ai.recallai.core.stt

import android.util.Log
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class TranscriptSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

class WhisperEngine {
    private var contextPtr: Long = 0L

    fun loadModel(modelPath: String) {
        release()
        contextPtr = WhisperNative.initContext(modelPath)
        require(contextPtr != 0L) { "Failed to load Whisper model at $modelPath" }
        Log.i(TAG, WhisperNative.getSystemInfo())
    }

    fun release() {
        if (contextPtr != 0L) {
            WhisperNative.freeContext(contextPtr)
            contextPtr = 0L
        }
    }

    fun transcribeWav(wavFile: File, numThreads: Int = CpuThreads.forWhisper()): List<TranscriptSegment> {
        val pcm = read16kMonoPcm(wavFile)
        return transcribePcm(pcm, numThreads)
    }

    fun transcribePcm(pcm: FloatArray, numThreads: Int = CpuThreads.forWhisper()): List<TranscriptSegment> {
        require(contextPtr != 0L) { "Model not loaded" }
        val audioSec = pcm.size / 16000.0
        require(audioSec >= 0.5) {
            "Recording too short (${"%.1f".format(audioSec)}s). Hold Record and speak for at least 1 second."
        }
        val wallStart = System.nanoTime()
        val ok = WhisperNative.fullTranscribe(contextPtr, numThreads, pcm)
        val wallMs = (System.nanoTime() - wallStart) / 1_000_000
        val wallSec = wallMs / 1000.0
        val rtf = if (wallSec > 0) audioSec / wallSec else 0.0
        Log.i(TAG, "STT done: audio=${"%.1f".format(audioSec)}s wall=${"%.1f".format(wallSec)}s RTF=${"%.2f".format(rtf)}")
        require(ok) { "Speech recognition failed. Try again with a quieter room or re-download models." }

        val count = WhisperNative.getSegmentCount(contextPtr)
        val segments = (0 until count).map { i ->
            TranscriptSegment(
                startMs = WhisperNative.getSegmentStartMs(contextPtr, i),
                endMs = WhisperNative.getSegmentEndMs(contextPtr, i),
                text = WhisperNative.getSegmentText(contextPtr, i).trim(),
            )
        }.filter { it.text.isNotEmpty() }
        require(segments.isNotEmpty()) {
            "No speech detected. Check microphone permission and speak clearly while recording."
        }
        return segments
    }

    companion object {
        private const val TAG = "RecallAI-STT"

        /** Minimal PCM reader for 16-bit mono WAV at 16 kHz. */
        fun read16kMonoPcm(wavFile: File): FloatArray {
            val bytes = wavFile.readBytes()
            require(bytes.size > 44) { "Invalid WAV" }
            val channels = ByteBuffer.wrap(bytes, 22, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt()
            val sampleRate = ByteBuffer.wrap(bytes, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int
            require(channels == 1) { "Expected mono WAV, got $channels channels" }
            require(sampleRate == 16000) { "Expected 16kHz WAV, got $sampleRate Hz" }
            val dataOffset = 44
            val samples = (bytes.size - dataOffset) / 2
            val out = FloatArray(samples)
            var o = 0
            var i = dataOffset
            while (i + 1 < bytes.size) {
                val s = ByteBuffer.wrap(bytes, i, 2).order(ByteOrder.LITTLE_ENDIAN).short
                out[o++] = s / 32768.0f
                i += 2
            }
            return if (o == samples) out else out.copyOf(o)
        }
    }
}
