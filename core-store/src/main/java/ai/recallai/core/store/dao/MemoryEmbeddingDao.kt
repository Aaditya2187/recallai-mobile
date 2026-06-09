package ai.recallai.core.store.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ai.recallai.core.store.entity.MemoryEmbeddingEntity

@Dao
interface MemoryEmbeddingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MemoryEmbeddingEntity): Long

    @Query("SELECT * FROM memory_embeddings")
    suspend fun all(): List<MemoryEmbeddingEntity>

    @Query("SELECT * FROM memory_embeddings WHERE memoryId = :memoryId LIMIT 1")
    suspend fun getByMemory(memoryId: String): MemoryEmbeddingEntity?

    @Query("SELECT memoryId FROM memory_embeddings")
    suspend fun indexedMemoryIds(): List<String>

    @Query("DELETE FROM memory_embeddings WHERE memoryId = :memoryId")
    suspend fun deleteByMemory(memoryId: String): Int
}
