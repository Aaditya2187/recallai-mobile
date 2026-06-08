package ai.recallai.core.rag

import ai.recallai.core.embed.OnnxMiniLmEmbedder
import ai.recallai.core.stt.WhisperEngine
import ai.recallai.core.store.EmbeddingCodec
import ai.recallai.core.store.RecallDatabase
import ai.recallai.core.store.entity.MemoryEntity
import ai.recallai.core.store.entity.SegmentEmbeddingEntity
import ai.recallai.core.store.entity.SegmentEntity
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class IngestPipeline(
    private val db: RecallDatabase,
    private val whisper: WhisperEngine,
    private val embedder: OnnxMiniLmEmbedder,
) {
    suspend fun ingest(wavFile: File): String {
        val memoryId = UUID.randomUUID().toString()
        val title = "Meeting – ${SimpleDateFormat("dd MMM yyyy – HH:mm", Locale.US).format(Date())}"

        db.memoryDao().upsert(
            MemoryEntity(
                id = memoryId,
                title = title,
                createdAt = System.currentTimeMillis(),
                summary = null,
                sessionType = null,
                tagsJson = null,
                wavPath = wavFile.absolutePath,
            ),
        )

        val wallStart = System.nanoTime()
        val segments = whisper.transcribeWav(wavFile)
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
        val embeddings = ids.zip(segmentRows).map { (id, row) ->
            val vec = embedder.embed(row.text)
            SegmentEmbeddingEntity(segmentId = id, embedding = EmbeddingCodec.toBytes(vec))
        }
        db.segmentEmbeddingDao().insertAll(embeddings)

        val transcript = segmentRows.joinToString(" ") { it.text.trim() }
        val autoTitle = MemoryTitleGenerator.fromTranscript(transcript, title)
        db.memoryDao().updateTitle(memoryId, autoTitle)

        MemoryEmbeddingIndexer(db, embedder).indexMemory(memoryId)
        val wallSec = (System.nanoTime() - wallStart) / 1e9
        Log.i(TAG, "Ingest $memoryId: ${segmentRows.size} segments, title=\"$autoTitle\" in ${"%.1f".format(wallSec)}s")
        return memoryId
    }

    companion object {
        private const val TAG = "IngestPipeline"
    }
}
