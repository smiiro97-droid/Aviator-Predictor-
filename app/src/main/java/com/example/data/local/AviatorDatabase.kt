package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [RoundRecordEntity::class], version = 1, exportSchema = false)
abstract class AviatorDatabase : RoomDatabase() {
    abstract fun roundRecordDao(): RoundRecordDao

    companion object {
        @Volatile
        private var INSTANCE: AviatorDatabase? = null

        fun getInstance(context: Context): AviatorDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AviatorDatabase::class.java,
                    "aviator_pulse.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
