package ai.recallai.core.store.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "segment_embeddings")
data class SegmentEmbeddingEntity(
    @PrimaryKey val segmentId: Long,
    val embedding: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as SegmentEmbeddingEntity
        return segmentId == other.segmentId && embedding.contentEquals(other.embedding)
    }

    override fun hashCode(): Int {
        var result = segmentId.hashCode()
        result = 31 * result + embedding.contentHashCode()
        return result
    }
}
