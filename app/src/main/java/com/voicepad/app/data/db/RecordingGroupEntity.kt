package com.voicepad.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recording_groups")
data class RecordingGroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorKey: String = GroupColorKey.TERRACOTTA.key,
    val iconKey: String = GroupIconKey.FOLDER.key,
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long,
)

enum class GroupColorKey(
    val key: String,
    val label: String,
    val lightArgb: Long,
    val darkArgb: Long,
) {
    TERRACOTTA("terracotta", "Terracotta", 0xFFC4492DL, 0xFFF27B5EL),
    AMBER("amber", "Amber", 0xFFA86416L, 0xFFE8AE5BL),
    SAGE("sage", "Sage", 0xFF3E6B48L, 0xFF8CC999L),
    TEAL("teal", "Teal", 0xFF1F6B75L, 0xFF79CCD6L),
    COBALT("cobalt", "Cobalt", 0xFF2D5DA8L, 0xFF89B4F8L),
    PLUM("plum", "Plum", 0xFF7A4485L, 0xFFD99CE3L),
    SLATE("slate", "Slate", 0xFF5A6169L, 0xFFB0B8C2L);

    companion object {
        fun fromKey(raw: String?): GroupColorKey =
            entries.firstOrNull { it.key == raw } ?: TERRACOTTA
    }
}

enum class GroupIconKey(
    val key: String,
    val label: String,
) {
    FOLDER("folder", "Folder"),
    WORK("work", "Work"),
    SCHOOL("school", "Study"),
    LIGHTBULB("lightbulb", "Ideas"),
    PERSON("person", "Personal"),
    GROUPS("groups", "Meetings"),
    MUSIC("music", "Audio"),
    BOOKMARK("bookmark", "Saved");

    companion object {
        fun fromKey(raw: String?): GroupIconKey =
            entries.firstOrNull { it.key == raw } ?: FOLDER
    }
}
