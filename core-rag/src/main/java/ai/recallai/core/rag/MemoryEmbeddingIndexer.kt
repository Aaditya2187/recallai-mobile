package ai.recallai.core.rag

import ai.recallai.core.embed.OnnxMiniLmEmbedder
import ai.recallai.core.store.EmbeddingCodec
import ai.recallai.core.store.RecallDatabase
import ai.recallai.core.store.entity.MemoryEmbeddingEntity
import android.util.Log

/**
 * Builds one embedding per recording (title + summary + tags + transcript)
 * so Ask Neo can route questions to the right memory.
 */
class MemoryEmbeddingIndexer(
    private val db: RecallDatabase,
    private val embedder: OnnxMiniLmEmbedder,
) {
    suspend fun indexMemory(memoryId: String) {
        val memory = db.memoryDao().getById(memoryId) ?: return
        val segments = db.segmentDao().byMemory(memoryId)
        if (segments.isEmpty()) return
        val text = MemoryEmbedText.build(memory, segments)
        val vec = embedder.embed(text)
        db.memoryEmbeddingDao().upsert(
            MemoryEmbeddingEntity(
                memoryId = memoryId,
                embedding = EmbeddingCodec.toBytes(vec),
                indexedAt = System.currentTimeMillis(),
            ),
        )
        Log.i(TAG, "Indexed memory $memoryId (${text.length} chars)")
    }

    suspend fun backfillMissing() {
        val all = db.memoryDao().listAll()
        val indexed = db.memoryEmbeddingDao().indexedMemoryIds().toSet()
        val missing = all.filter { it.id !in indexed }
        for (m in missing) {
            indexMemory(m.id)
        }
        if (missing.isNotEmpty()) {
            Log.i(TAG, "Backfilled ${missing.size} memory embedding(s)")
        }
    }

    companion object {
        private const val TAG = "MemoryEmbeddingIndexer"
    }
}
