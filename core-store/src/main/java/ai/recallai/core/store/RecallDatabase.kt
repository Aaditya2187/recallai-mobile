package ai.recallai.core.store

import androidx.room.Database
import androidx.room.RoomDatabase
import ai.recallai.core.store.dao.MemoryDao
import ai.recallai.core.store.dao.MemoryEmbeddingDao
import ai.recallai.core.store.dao.SegmentDao
import ai.recallai.core.store.dao.SegmentEmbeddingDao
import ai.recallai.core.store.entity.MemoryEntity
import ai.recallai.core.store.entity.MemoryEmbeddingEntity
import ai.recallai.core.store.entity.SegmentEmbeddingEntity
import ai.recallai.core.store.entity.SegmentEntity

@Database(
    entities = [
        MemoryEntity::class,
        SegmentEntity::class,
        SegmentEmbeddingEntity::class,
        MemoryEmbeddingEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class RecallDatabase : RoomDatabase() {
    abstract fun memoryDao(): MemoryDao
    abstract fun segmentDao(): SegmentDao
    abstract fun segmentEmbeddingDao(): SegmentEmbeddingDao
    abstract fun memoryEmbeddingDao(): MemoryEmbeddingDao
}
