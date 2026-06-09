package ai.recallai.core.rag

import ai.recallai.benchmark.BenchmarkLog
import ai.recallai.core.embed.OnnxMiniLmEmbedder
import ai.recallai.core.stt.WhisperEngine
import ai.recallai.core.store.EmbeddingCodec
import ai.recallai.core.store.MemoryStore
import ai.recallai.core.store.RecallDatabase
import ai.recallai.core.store.entity.MemoryEntity
import ai.recallai.core.store.entity.SegmentEmbeddingEntity
import ai.recallai.core.store.entity.SegmentEntity
import android.util.Log
import kotlinx.coroutines.withTimeout
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

typealias IngestProgress = (message: String) -> Unit
typealias IngestTranscriptReady = suspend (memoryId: String) -> Unit

class IngestPipeline(
    private val db: RecallDatabase,
    private val whisper: WhisperEngine,
    private val embedder: OnnxMiniLmEmbedder,
    private val memoryStore: MemoryStore = MemoryStore(db),
) {
    suspend fun ingest(
        wavFile: File,
        onProgress: IngestProgress = {},
        onTranscriptReady: IngestTranscriptReady = {},
    ): String {
        require(wavFile.exists() && wavFile.length() > 44) {
            "Recording file missing or empty. Tap Record, speak, then Stop & ingest."
        }

        val pcm = WhisperEngine.read16kMonoPcm(wavFile)
        val audioSec = pcm.size / 16000.0
        val estMin = (audioSec * 1.5 / 60.0).coerceAtLeast(0.3)
        onProgress(
            "Transcribing ${"%.0f".format(audioSec)}s (~${"%.0f".format(estMin)}–${"%.0f".format(estMin * 2)} min)…",
        )

        val wallStart = System.nanoTime()
        val sttStart = System.nanoTime()
        val segments = whisper.transcribePcm(pcm)
        val sttMs = System.nanoTime() - sttStart
        val rtf = if (sttMs > 0) audioSec / (sttMs / 1e9) else 0.0
        BenchmarkLog.logTiming(
            label = "ingest_stt",
            wallMs = sttMs / 1_000_000,
            extra = "${segments.size} segments · RTF=${"%.2f".format(rtf)}",
        )
        whisper.release()

        onProgress("Saving ${segments.size} segment(s)…")

        val memoryId = UUID.randomUUID().toString()
        val defaultTitle = "Meeting – ${SimpleDateFormat("dd MMM yyyy – HH:mm", Locale.US).format(Date())}"
        db.memoryDao().upsert(
            MemoryEntity(
                id = memoryId,
                title = defaultTitle,
                createdAt = System.currentTimeMillis(),
                summary = null,
                sessionType = null,
                tagsJson = null,
                wavPath = wavFile.absolutePath,
            ),
        )

        var transcriptSaved = false
        var embedMs = 0L
        try {
            val segmentRows = segments.map { seg ->
                SegmentEntity(
                    memoryId = memoryId,
                    startMs = seg.startMs,
                    endMs = seg.endMs,
                    speaker = "Speaker",
                    text = seg.text,
                )
            }
            val ids = db.segmentDao().insertAll(segmentRows)

            val transcript = segmentRows.joinToString(" ") { it.text.trim() }
            val autoTitle = MemoryTitleGenerator.fromTranscript(transcript, defaultTitle)
            val autoTags = MemoryTagGenerator.fromTranscript(transcript)
            db.memoryDao().updateTitleAndTags(
                memoryId,
                autoTitle,
                MemoryTagGenerator.toJson(autoTags),
            )
            transcriptSaved = true
            onTranscriptReady(memoryId)

            onProgress("Building search index (${segmentRows.size} chunks)…")
            try {
                val embedStart = System.nanoTime()
                val vectors = embedder.embedAll(segmentRows.map { it.text })
                val embeddings = ids.zip(vectors).map { (id, vec) ->
                    SegmentEmbeddingEntity(segmentId = id, embedding = EmbeddingCodec.toBytes(vec))
                }
                db.segmentEmbeddingDao().insertAll(embeddings)
                embedMs = (System.nanoTime() - embedStart) / 1_000_000
                BenchmarkLog.logTiming(
                    label = "ingest_embed",
                    wallMs = embedMs,
                    extra = "${segmentRows.size} segment embeddings",
                )
            } catch (e: Exception) {
                Log.e(TAG, "Segment embedding failed — memory kept, search may be weaker", e)
                BenchmarkLog.logMetric("ingest", "embed_warn", e.message ?: "embed failed")
            }

            onProgress("Finishing up…")
            try {
                withTimeout(INDEX_TIMEOUT_MS) {
                    MemoryEmbeddingIndexer(db, embedder).indexMemory(memoryId)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Memory-level index skipped — memory still saved", e)
                BenchmarkLog.logMetric("ingest", "index_warn", e.message ?: "index skipped")
            }

            val wallMs = (System.nanoTime() - wallStart) / 1_000_000
            Log.i(
                TAG,
                "Ingest $memoryId: ${segmentRows.size} segments, title=\"$autoTitle\" in ${"%.1f".format(wallMs / 1000.0)}s",
            )
            BenchmarkLog.logTiming(
                label = "ingest_total",
                wallMs = wallMs,
                extra = "${segmentRows.size} segments · STT ${sttMs / 1_000_000}ms · embed ${embedMs}ms",
            )
            return memoryId
        } catch (e: Exception) {
            if (!transcriptSaved) {
                memoryStore.deleteMemoryFully(memoryId)
            } else {
                Log.e(TAG, "Ingest error after transcript saved — keeping memory $memoryId", e)
            }
            throw e
        }
    }

    companion object {
        private const val TAG = "IngestPipeline"
        private const val INDEX_TIMEOUT_MS = 45_000L
    }
}
