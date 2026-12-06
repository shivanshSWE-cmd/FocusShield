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
        ImportantQuestionEntity::class,
        FocusSessionEntity::class,
        MonitoredAppEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class FocusShieldDatabase : RoomDatabase() {

    abstract fun studyTaskDao(): StudyTaskDao
    abstract fun importantQuestionDao(): ImportantQuestionDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun monitoredAppDao(): MonitoredAppDao

    companion object {
        @Volatile
        private var INSTANCE: FocusShieldDatabase? = null

        private val MIGRATION_1_3 = object : Migration(1, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                rebuildV3TablesPreservingTasks(db, fromV1 = true)
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                rebuildV3TablesPreservingTasks(db, fromV1 = false)
            }
        }

        private fun rebuildV3TablesPreservingTasks(db: SupportSQLiteDatabase, fromV1: Boolean) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `study_tasks_v3` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `title` TEXT NOT NULL,
                    `category` TEXT NOT NULL,
                    `scheduledTimeEpochMillis` INTEGER,
                    `isCompleted` INTEGER NOT NULL,
                    `completedAtEpochMillis` INTEGER,
                    `createdAtEpochMillis` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            if (fromV1) {
                db.execSQL(
                    """
                    INSERT INTO `study_tasks_v3` (id, title, category, scheduledTimeEpochMillis, isCompleted, completedAtEpochMillis, createdAtEpochMillis)
                    SELECT id, title,
                        CASE WHEN lower(subjectTag) LIKE '%cod%' THEN 'Coding' ELSE 'Study' END,
                        NULL, isCompleted,
                        CASE WHEN isCompleted = 1 THEN createdAtEpochMillis ELSE NULL END,
                        createdAtEpochMillis
                    FROM `study_tasks`
                    """.trimIndent()
                )
            } else {
                db.execSQL(
                    """
                    INSERT INTO `study_tasks_v3` (id, title, category, scheduledTimeEpochMillis, isCompleted, completedAtEpochMillis, createdAtEpochMillis)
                    SELECT id, title,
                        CASE WHEN lower(subjectTag) LIKE '%cod%' THEN 'Coding' ELSE 'Study' END,
                        scheduledTimeEpochMillis, isCompleted, completedAtEpochMillis,
                        COALESCE(completedAtEpochMillis, 0)
                    FROM `study_tasks`
                    """.trimIndent()
                )
            }
            db.execSQL("DROP TABLE IF EXISTS `study_tasks`")
            db.execSQL("ALTER TABLE `study_tasks_v3` RENAME TO `study_tasks`")

            db.execSQL("DROP TABLE IF EXISTS `lock_logs`")
            db.execSQL("DROP TABLE IF EXISTS `flashcards`")
            db.execSQL("DROP TABLE IF EXISTS `app_rules`")
            db.execSQL("DROP TABLE IF EXISTS `distraction_logs`")
            db.execSQL("DROP TABLE IF EXISTS `focus_sessions`")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `important_questions` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `category` TEXT NOT NULL,
                    `question` TEXT NOT NULL,
                    `answer` TEXT NOT NULL,
                    `revisionNote` TEXT NOT NULL,
                    `isStarred` INTEGER NOT NULL,
                    `timesReviewed` INTEGER NOT NULL,
                    `lastReviewedEpochMillis` INTEGER
                )
                """.trimIndent()
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `focus_sessions` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `taskId` INTEGER,
                    `category` TEXT NOT NULL,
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
                CREATE TABLE IF NOT EXISTS `monitored_apps` (
                    `packageName` TEXT NOT NULL,
                    `appName` TEXT NOT NULL,
                    `isMonitored` INTEGER NOT NULL,
                    PRIMARY KEY(`packageName`)
                )
                """.trimIndent()
            )
        }

        fun getInstance(context: Context): FocusShieldDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FocusShieldDatabase::class.java,
                    "focus_shield.db"
                )
                    .addMigrations(MIGRATION_1_3, MIGRATION_2_3)
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
