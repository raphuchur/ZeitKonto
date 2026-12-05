package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TimeEntryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ZeitKontoDatabase : RoomDatabase() {

    abstract fun timeEntryDao(): TimeEntryDao

    companion object {
        @Volatile
        private var instance: ZeitKontoDatabase? = null

        fun getInstance(context: Context): ZeitKontoDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZeitKontoDatabase::class.java,
                    "zeitkonto_local.db"
                ).build().also { instance = it }
            }
        }
    }
}
