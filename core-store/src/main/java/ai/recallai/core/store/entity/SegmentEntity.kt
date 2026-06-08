package ai.recallai.core.store.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "segments",
    indices = [Index("memoryId")],
)
data class SegmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memoryId: String,
    val startMs: Long,
    val endMs: Long,
    val speaker: String,
    val text: String,
)
