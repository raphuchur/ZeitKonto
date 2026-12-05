package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

enum class EntryType(val storageValue: String) {
    WORK("WORK"),
    SD_BOOKING("SD_BOOKING");

    companion object {
        fun fromStorage(raw: String): EntryType =
            entries.firstOrNull { it.storageValue == raw } ?: WORK
    }
}

enum class EntrySource(val storageValue: String) {
    CLOCK("CLOCK"),
    MANUAL("MANUAL"),
    SD("SD");

    companion object {
        fun fromStorage(raw: String): EntrySource =
            entries.firstOrNull { it.storageValue == raw } ?: MANUAL
    }
}

enum class ThemeMode(val storageValue: String) {
    SYSTEM("SYSTEM"),
    LIGHT("LIGHT"),
    DARK("DARK");

    companion object {
        fun fromStorage(raw: String?): ThemeMode =
            entries.firstOrNull { it.storageValue == raw } ?: SYSTEM
    }
}

@Entity(
    tableName = "time_entries",
    indices = [
        Index(value = ["uuid"], unique = true),
        Index(value = ["yearMonth"]),
        Index(value = ["dateEpochDay"])
    ]
)
data class TimeEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val uuid: String = UUID.randomUUID().toString(),
    val type: String = EntryType.WORK.storageValue,
    val dateEpochDay: Long,
    val yearMonth: String,
    val startTimeMinutes: Int? = null,
    val endTimeMinutes: Int? = null,
    val grossMinutes: Int,
    val breakMinutes: Int = 0,
    val netMinutes: Int,
    val signedMinutes: Int,
    val note: String = "",
    val source: String = EntrySource.MANUAL.storageValue,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val entryType: EntryType
        get() = EntryType.fromStorage(type)

    val entrySource: EntrySource
        get() = EntrySource.fromStorage(source)
}
