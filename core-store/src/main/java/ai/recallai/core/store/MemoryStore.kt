package ai.recallai.core.store

import androidx.room.withTransaction

class MemoryStore(private val db: RecallDatabase) {
    suspend fun deleteMemoryFully(memoryId: String) {
        db.withTransaction {
            val segmentIds = db.segmentDao().byMemory(memoryId).map { it.id }
            if (segmentIds.isNotEmpty()) {
                db.segmentEmbeddingDao().deleteBySegmentIds(segmentIds)
            }
            db.segmentDao().deleteByMemory(memoryId)
            db.memoryEmbeddingDao().deleteByMemory(memoryId)
            db.memoryDao().deleteById(memoryId)
        }
    }

    /** Removes failed ingests that never got transcript segments. */
    suspend fun cleanupOrphanMemories() {
        db.withTransaction {
            for (memory in db.memoryDao().listAll()) {
                if (db.segmentDao().byMemory(memory.id).isEmpty()) {
                    db.memoryEmbeddingDao().deleteByMemory(memory.id)
                    db.memoryDao().deleteById(memory.id)
                }
            }
        }
    }
}
