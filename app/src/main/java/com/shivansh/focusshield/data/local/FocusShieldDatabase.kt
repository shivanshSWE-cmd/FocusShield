package com.shivansh.focusshield.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        StudyTaskEntity::class,
        FocusSessionEntity::class,
        FlashcardEntity::class,
        AppRuleEntity::class,
        DistractionLogEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class FocusShieldDatabase : RoomDatabase() {

    abstract fun studyTaskDao(): StudyTaskDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun flashcardDao(): FlashcardDao
    abstract fun appRuleDao(): AppRuleDao
    abstract fun distractionLogDao(): DistractionLogDao

    companion object {
        @Volatile
        private var INSTANCE: FocusShieldDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Rebuild study_tasks into v2 schema preserving existing titles, tags, and completion state.
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_tasks_v2` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subjectTag` TEXT NOT NULL,
                        `priority` INTEGER NOT NULL,
                        `estimatedPomodoros` INTEGER NOT NULL,
                        `completedPomodoros` INTEGER NOT NULL,
                        `scheduledTimeEpochMillis` INTEGER,
                        `recurrenceRule` TEXT NOT NULL,
                        `customDaysMask` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `completedAtEpochMillis` INTEGER,
                        `spacedRepetitionStage` INTEGER NOT NULL,
                        `nextReviewEpochMillis` INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `study_tasks_v2` (
                        id, title, subjectTag, priority, estimatedPomodoros, completedPomodoros,
                        scheduledTimeEpochMillis, recurrenceRule, customDaysMask, isCompleted,
                        completedAtEpochMillis, spacedRepetitionStage, nextReviewEpochMillis
                    )
                    SELECT
                        id,
                        title,
                        subjectTag,
                        2,
                        2,
                        0,
                        NULL,
                        CASE WHEN isDailyRecurring = 1 THEN 'DAILY' ELSE 'NONE' END,
                        0,
                        isCompleted,
                        CASE WHEN isCompleted = 1 THEN createdAtEpochMillis ELSE NULL END,
                        0,
                        NULL
                    FROM `study_tasks`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `study_tasks`")
                db.execSQL("ALTER TABLE `study_tasks_v2` RENAME TO `study_tasks`")

                // Create v2 tables
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `focus_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `taskId` INTEGER,
                        `subjectTag` TEXT NOT NULL,
                        `mode` TEXT NOT NULL,
                        `plannedDurationSec` INTEGER NOT NULL,
                        `actualDurationSec` INTEGER NOT NULL,
                        `startTimeEpochMillis` INTEGER NOT NULL,
                        `endTimeEpochMillis` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `blockedAttemptsCount` INTEGER NOT NULL,
                        FOREIGN KEY(`taskId`) REFERENCES `study_tasks`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_sessions_taskId` ON `focus_sessions` (`taskId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_sessions_startTimeEpochMillis` ON `focus_sessions` (`startTimeEpochMillis`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `flashcards` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `subjectTag` TEXT NOT NULL,
                        `question` TEXT NOT NULL,
                        `answer` TEXT NOT NULL,
                        `distractor1` TEXT NOT NULL,
                        `distractor2` TEXT NOT NULL,
                        `distractor3` TEXT NOT NULL,
                        `easeFactor` REAL NOT NULL,
                        `intervalDays` INTEGER NOT NULL,
                        `dueEpochMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `app_rules` (
                        `packageName` TEXT NOT NULL,
                        `appName` TEXT NOT NULL,
                        `ruleType` TEXT NOT NULL,
                        `dailyQuotaMinutes` INTEGER NOT NULL,
                        `usedTodayMinutes` INTEGER NOT NULL,
                        `scrollThresholdSeconds` INTEGER NOT NULL,
                        PRIMARY KEY(`packageName`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `distraction_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `packageName` TEXT NOT NULL,
                        `triggerType` TEXT NOT NULL,
                        `timestampEpochMillis` INTEGER NOT NULL,
                        `penaltyAppliedMinutes` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL("DROP TABLE IF EXISTS `lock_logs`")
            }
        }

        fun getInstance(context: Context): FocusShieldDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FocusShieldDatabase::class.java,
                    "focus_shield.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
