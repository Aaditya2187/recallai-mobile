package ai.recallai.core.store.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import ai.recallai.core.store.entity.SegmentEntity

@Dao
interface SegmentDao {
    @Insert
    suspend fun insertAll(segments: List<SegmentEntity>): List<Long>

    @Query("SELECT * FROM segments WHERE memoryId = :memoryId ORDER BY startMs")
    suspend fun byMemory(memoryId: String): List<SegmentEntity>

    @Query("SELECT * FROM segments WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SegmentEntity?

    @Query("DELETE FROM segments WHERE memoryId = :memoryId")
    suspend fun deleteByMemory(memoryId: String): Int
}
