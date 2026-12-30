package com.voicepad.app.data.db

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun fromTranscriptionStatus(status: TranscriptionStatus): String = status.name

    @TypeConverter
    fun toTranscriptionStatus(value: String): TranscriptionStatus =
        runCatching { TranscriptionStatus.valueOf(value) }
            .getOrDefault(TranscriptionStatus.FAILED)
}
