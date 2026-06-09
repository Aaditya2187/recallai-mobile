package ai.recallai.core.store.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ai.recallai.core.store.entity.SegmentEmbeddingEntity

@Dao
interface SegmentEmbeddingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SegmentEmbeddingEntity>): List<Long>

    @Query("SELECT * FROM segment_embeddings")
    suspend fun all(): List<SegmentEmbeddingEntity>

    @Query("DELETE FROM segment_embeddings WHERE segmentId IN (:segmentIds)")
    suspend fun deleteBySegmentIds(segmentIds: List<Long>): Int
}
