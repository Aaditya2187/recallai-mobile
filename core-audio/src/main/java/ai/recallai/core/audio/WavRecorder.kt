package ai.recallai.core.audio

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WavRecorder(
    private val maxDurationMs: Long = 60_000L,
    private val sampleRate: Int = 16_000,
) {
    private var audioRecord: AudioRecord? = null
    @Volatile
    var stopRequested: Boolean = false

    fun requestStop() {
        stopRequested = true
    }

    suspend fun recordToFile(outputFile: File): Long = withContext(Dispatchers.IO) {
        stopRequested = false
        val channelConfig = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, encoding)
        val bufferSize = maxOf(minBuf, sampleRate * 2)

        val record = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            channelConfig,
            encoding,
            bufferSize,
        )
        audioRecord = record
        require(record.state == AudioRecord.STATE_INITIALIZED) { "AudioRecord not initialized" }

        val pcm = mutableListOf<Short>()
        val start = System.currentTimeMillis()
        record.startRecording()
        val buf = ShortArray(bufferSize / 2)
        try {
            while (isActive && !stopRequested && System.currentTimeMillis() - start < maxDurationMs) {
                val read = record.read(buf, 0, buf.size)
                if (read > 0) {
                    for (i in 0 until read) pcm.add(buf[i])
                }
            }
        } finally {
            record.stop()
            record.release()
            audioRecord = null
        }

        writeWav(outputFile, pcm.toShortArray(), sampleRate)
        System.currentTimeMillis() - start
    }

    fun cancel() {
        audioRecord?.stop()
        audioRecord?.release()
        audioRecord = null
    }

    companion object {
        fun writeWav(file: File, samples: ShortArray, sampleRate: Int) {
            val dataSize = samples.size * 2
            FileOutputStream(file).use { out ->
                val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
                header.put("RIFF".toByteArray())
                header.putInt(36 + dataSize)
                header.put("WAVE".toByteArray())
                header.put("fmt ".toByteArray())
                header.putInt(16)
                header.putShort(1)
                header.putShort(1)
                header.putInt(sampleRate)
                header.putInt(sampleRate * 2)
                header.putShort(2)
                header.putShort(16)
                header.put("data".toByteArray())
                header.putInt(dataSize)
                out.write(header.array())
                val buf = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
                samples.forEach { buf.putShort(it) }
                out.write(buf.array())
            }
        }
    }
}
