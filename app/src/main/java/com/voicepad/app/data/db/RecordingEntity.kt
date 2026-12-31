package com.voicepad.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "recordings",
    indices = [Index(value = ["groupId"])],
)
data class RecordingEntity(
    @PrimaryKey val id: String,
    val title: String,
    val filePath: String,
    val createdAtEpochMs: Long,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val languageCode: String,
    val task: String,
    val status: TranscriptionStatus,
    val progressChunk: Int = 0,
    val totalChunks: Int = 0,
    val errorMessage: String? = null,
    val fullTranscript: String = "",
    val segmentsJson: String = "[]",
    val isTranscriptEdited: Boolean = false,
    val waveformPeaksJson: String = "[]",
    val groupId: String? = null,
    @ColumnInfo(defaultValue = "0")
    val isTitleUserEdited: Boolean = false,
    @ColumnInfo(defaultValue = "1")
    val channelCount: Int = 1,
)
