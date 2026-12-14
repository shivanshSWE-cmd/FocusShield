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
        MonitoredAppEntity::class,
        ScheduledWindowEntity::class,
        DailyStatEntity::class,
        CognitiveAttemptEntity::class,
        IqReportEntity::class
    ],
    version = 5,
    exportSchema = true
)
abstract class FocusShieldDatabase : RoomDatabase() {

    abstract fun studyTaskDao(): StudyTaskDao
    abstract fun importantQuestionDao(): ImportantQuestionDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun monitoredAppDao(): MonitoredAppDao
    abstract fun scheduledWindowDao(): ScheduledWindowDao
    abstract fun dailyStatDao(): DailyStatDao
    abstract fun cognitiveDao(): CognitiveDao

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

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                applyV4SchemaUpgrade(db)
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                applyV5CognitiveTables(db)
            }
        }

        private val MIGRATION_1_4 = object : Migration(1, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                rebuildV3TablesPreservingTasks(db, fromV1 = true)
                applyV4SchemaUpgrade(db)
            }
        }

        private val MIGRATION_2_4 = object : Migration(2, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                rebuildV3TablesPreservingTasks(db, fromV1 = false)
                applyV4SchemaUpgrade(db)
            }
        }

        private val MIGRATION_3_5 = object : Migration(3, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                applyV4SchemaUpgrade(db)
                applyV5CognitiveTables(db)
            }
        }

        private fun applyV5CognitiveTables(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `cognitive_attempts` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `domain` TEXT NOT NULL,
                    `difficultyTier` INTEGER NOT NULL,
                    `isCorrect` INTEGER NOT NULL,
                    `reactionLatencyMs` INTEGER NOT NULL,
                    `xpAwarded` INTEGER NOT NULL,
                    `timestampEpochMillis` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_cognitive_attempts_timestampEpochMillis` ON `cognitive_attempts` (`timestampEpochMillis`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `iq_reports` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `candidateName` TEXT NOT NULL,
                    `estimatedIq` INTEGER NOT NULL,
                    `thetaScore` REAL NOT NULL,
                    `percentile` REAL NOT NULL,
                    `stanine` INTEGER NOT NULL,
                    `tScore` INTEGER NOT NULL,
                    `patternScore` INTEGER NOT NULL,
                    `memoryScore` INTEGER NOT NULL,
                    `spatialScore` INTEGER NOT NULL,
                    `speedScore` INTEGER NOT NULL,
                    `durationSec` INTEGER NOT NULL,
                    `correctCount` INTEGER NOT NULL,
                    `totalItems` INTEGER NOT NULL,
                    `isMensaSelfReport` INTEGER NOT NULL,
                    `pdfFilePath` TEXT NOT NULL,
                    `createdAtEpochMillis` INTEGER NOT NULL
                )
                """.trimIndent()
            )
        }

        private fun applyV4SchemaUpgrade(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `monitored_apps` ADD COLUMN `dailyMinuteCap` INTEGER NOT NULL DEFAULT 30")
            db.execSQL("ALTER TABLE `monitored_apps` ADD COLUMN `dailyOpenCap` INTEGER NOT NULL DEFAULT 6")
            db.execSQL("ALTER TABLE `monitored_apps` ADD COLUMN `opensToday` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `monitored_apps` ADD COLUMN `lastOpenDayKey` INTEGER NOT NULL DEFAULT 0")

            db.execSQL("ALTER TABLE `focus_sessions` ADD COLUMN `sessionMode` TEXT NOT NULL DEFAULT 'LOCK_12M'")
            db.execSQL("ALTER TABLE `focus_sessions` ADD COLUMN `xpEarned` INTEGER NOT NULL DEFAULT 0")

            db.execSQL("ALTER TABLE `important_questions` ADD COLUMN `masteredCount` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `important_questions` ADD COLUMN `nextReviewEpochMillis` INTEGER NOT NULL DEFAULT 0")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `scheduled_windows` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `label` TEXT NOT NULL,
                    `startMinutesOfDay` INTEGER NOT NULL,
                    `endMinutesOfDay` INTEGER NOT NULL,
                    `isEnabled` INTEGER NOT NULL,
                    `strictBeastMode` INTEGER NOT NULL
                )
                """.trimIndent()
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `daily_stats` (
                    `dayEpochKey` INTEGER PRIMARY KEY NOT NULL,
                    `focusMinutes` INTEGER NOT NULL,
                    `doomscrollMinutes` INTEGER NOT NULL,
                    `reelsOpened` INTEGER NOT NULL,
                    `urgesResisted` INTEGER NOT NULL,
                    `xpEarned` INTEGER NOT NULL,
                    `treeHealth` INTEGER NOT NULL,
                    `hourlyUrgesCsv` TEXT NOT NULL,
                    `morningRecapShown` INTEGER NOT NULL
                )
                """.trimIndent()
            )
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
                    .addMigrations(MIGRATION_1_3, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_1_4, MIGRATION_2_4, MIGRATION_3_5)
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
