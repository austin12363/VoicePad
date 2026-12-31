package com.voicepad.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [RecordingEntity::class, RecordingGroupEntity::class],
    version = 2,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class VoicePadDatabase : RoomDatabase() {
    abstract fun recordingDao(): RecordingDao
    abstract fun recordingGroupDao(): RecordingGroupDao

    companion object {
        private const val DATABASE_NAME = "voicepad.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recording_groups` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `colorKey` TEXT NOT NULL,
                        `iconKey` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `groupId` TEXT")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `isTitleUserEdited` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `channelCount` INTEGER NOT NULL DEFAULT 1")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_recordings_groupId` ON `recordings` (`groupId`)",
                )
            }
        }

        @Volatile
        private var instance: VoicePadDatabase? = null

        fun getInstance(context: Context): VoicePadDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    VoicePadDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
