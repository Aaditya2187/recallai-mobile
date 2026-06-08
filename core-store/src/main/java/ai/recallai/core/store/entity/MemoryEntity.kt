package ai.recallai.core.store.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val createdAt: Long,
    val summary: String?,
    val sessionType: String?,
    val tagsJson: String?,
    val wavPath: String,
)
