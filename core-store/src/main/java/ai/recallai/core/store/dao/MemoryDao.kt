package ai.recallai.core.store.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ai.recallai.core.store.entity.MemoryEntity

@Dao
interface MemoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(memory: MemoryEntity): Long

    @Query("SELECT * FROM memories ORDER BY createdAt DESC")
    suspend fun listAll(): List<MemoryEntity>

    @Query("SELECT * FROM memories WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MemoryEntity?

    @Query("SELECT * FROM memories WHERE createdAt >= :fromMs AND (:toMs IS NULL OR createdAt < :toMs) ORDER BY createdAt DESC")
    suspend fun listInTimeRange(fromMs: Long, toMs: Long?): List<MemoryEntity>

    @Query("UPDATE memories SET title = :title, summary = :summary, sessionType = :sessionType, tagsJson = :tagsJson WHERE id = :id")
    suspend fun updateEnrichment(id: String, title: String, summary: String?, sessionType: String?, tagsJson: String?): Int

    @Query("UPDATE memories SET title = :title WHERE id = :id")
    suspend fun updateTitle(id: String, title: String): Int

    @Query("UPDATE memories SET title = :title, tagsJson = :tagsJson WHERE id = :id")
    suspend fun updateTitleAndTags(id: String, title: String, tagsJson: String?): Int

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteById(id: String): Int
}
