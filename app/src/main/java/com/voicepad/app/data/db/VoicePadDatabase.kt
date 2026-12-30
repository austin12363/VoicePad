package com.voicepad.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [RecordingEntity::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class VoicePadDatabase : RoomDatabase() {
    abstract fun recordingDao(): RecordingDao

    companion object {
        private const val DATABASE_NAME = "voicepad.db"

        @Volatile
        private var instance: VoicePadDatabase? = null

        fun getInstance(context: Context): VoicePadDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    VoicePadDatabase::class.java,
                    DATABASE_NAME,
                ).build().also { instance = it }
            }
    }
}
