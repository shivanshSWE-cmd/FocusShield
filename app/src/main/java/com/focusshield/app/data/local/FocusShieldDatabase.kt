package com.focusshield.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [StudyTaskEntity::class, LockLogEntity::class],
    version = 1,
    exportSchema = true
)
abstract class FocusShieldDatabase : RoomDatabase() {

    abstract fun studyTaskDao(): StudyTaskDao
    abstract fun lockLogDao(): LockLogDao

    companion object {
        @Volatile
        private var INSTANCE: FocusShieldDatabase? = null

        fun getInstance(context: Context): FocusShieldDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FocusShieldDatabase::class.java,
                    "focus_shield.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
