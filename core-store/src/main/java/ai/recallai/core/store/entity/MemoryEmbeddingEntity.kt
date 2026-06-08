package ai.recallai.core.store.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "memory_embeddings")
data class MemoryEmbeddingEntity(
    @PrimaryKey val memoryId: String,
    val embedding: ByteArray,
    val indexedAt: Long,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as MemoryEmbeddingEntity
        return memoryId == other.memoryId && embedding.contentEquals(other.embedding)
    }

    override fun hashCode(): Int = memoryId.hashCode()
}
