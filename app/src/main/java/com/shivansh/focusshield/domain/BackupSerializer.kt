package com.shivansh.focusshield.domain

import com.shivansh.focusshield.data.local.AppRuleEntity
import com.shivansh.focusshield.data.local.DistractionLogEntity
import com.shivansh.focusshield.data.local.FlashcardEntity
import com.shivansh.focusshield.data.local.FocusSessionEntity
import com.shivansh.focusshield.data.local.FocusShieldDatabase
import com.shivansh.focusshield.data.local.StudyTaskEntity
import org.json.JSONArray
import org.json.JSONObject

/**
 * Offline-first JSON & CSV backup serializer for tasks, flashcards, app shield rules,
 * and focus sessions.
 */
object BackupSerializer {

    suspend fun exportJson(db: FocusShieldDatabase): String {
        val root = JSONObject()
        root.put("schemaVersion", 2)
        root.put("exportedAtEpochMillis", System.currentTimeMillis())

        val tasksArray = JSONArray()
        db.studyTaskDao().getAllTasks().forEach { t ->
            tasksArray.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("subjectTag", t.subjectTag)
                    put("priority", t.priority)
                    put("estimatedPomodoros", t.estimatedPomodoros)
                    put("completedPomodoros", t.completedPomodoros)
                    put("scheduledTimeEpochMillis", t.scheduledTimeEpochMillis ?: JSONObject.NULL)
                    put("recurrenceRule", t.recurrenceRule)
                    put("customDaysMask", t.customDaysMask)
                    put("isCompleted", t.isCompleted)
                    put("completedAtEpochMillis", t.completedAtEpochMillis ?: JSONObject.NULL)
                    put("spacedRepetitionStage", t.spacedRepetitionStage)
                    put("nextReviewEpochMillis", t.nextReviewEpochMillis ?: JSONObject.NULL)
                }
            )
        }
        root.put("tasks", tasksArray)

        val cardsArray = JSONArray()
        db.flashcardDao().getAllFlashcards().forEach { c ->
            cardsArray.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("subjectTag", c.subjectTag)
                    put("question", c.question)
                    put("answer", c.answer)
                    put("distractor1", c.distractor1)
                    put("distractor2", c.distractor2)
                    put("distractor3", c.distractor3)
                    put("easeFactor", c.easeFactor.toDouble())
                    put("intervalDays", c.intervalDays)
                    put("dueEpochMillis", c.dueEpochMillis)
                }
            )
        }
        root.put("flashcards", cardsArray)

        val rulesArray = JSONArray()
        db.appRuleDao().getAllRules().forEach { r ->
            rulesArray.put(
                JSONObject().apply {
                    put("packageName", r.packageName)
                    put("appName", r.appName)
                    put("ruleType", r.ruleType)
                    put("dailyQuotaMinutes", r.dailyQuotaMinutes)
                    put("usedTodayMinutes", r.usedTodayMinutes)
                    put("scrollThresholdSeconds", r.scrollThresholdSeconds)
                }
            )
        }
        root.put("appRules", rulesArray)

        val sessionsArray = JSONArray()
        db.focusSessionDao().getAllSessions().forEach { s ->
            sessionsArray.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("taskId", s.taskId ?: JSONObject.NULL)
                    put("subjectTag", s.subjectTag)
                    put("mode", s.mode)
                    put("plannedDurationSec", s.plannedDurationSec)
                    put("actualDurationSec", s.actualDurationSec)
                    put("startTimeEpochMillis", s.startTimeEpochMillis)
                    put("endTimeEpochMillis", s.endTimeEpochMillis)
                    put("status", s.status)
                    put("blockedAttemptsCount", s.blockedAttemptsCount)
                }
            )
        }
        root.put("sessions", sessionsArray)

        val logsArray = JSONArray()
        db.distractionLogDao().getAllLogs().forEach { l ->
            logsArray.put(
                JSONObject().apply {
                    put("id", l.id)
                    put("packageName", l.packageName)
                    put("triggerType", l.triggerType)
                    put("timestampEpochMillis", l.timestampEpochMillis)
                    put("penaltyAppliedMinutes", l.penaltyAppliedMinutes)
                }
            )
        }
        root.put("distractionLogs", logsArray)

        return root.toString(2)
    }

    suspend fun importJson(db: FocusShieldDatabase, jsonString: String): Int {
        val root = JSONObject(jsonString)
        var importedCount = 0

        root.optJSONArray("tasks")?.let { arr ->
            val tasks = mutableListOf<StudyTaskEntity>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                tasks.add(
                    StudyTaskEntity(
                        id = 0L,
                        title = o.getString("title"),
                        subjectTag = o.optString("subjectTag", "Study"),
                        priority = o.optInt("priority", StudyTaskEntity.PRIORITY_MEDIUM),
                        estimatedPomodoros = o.optInt("estimatedPomodoros", 2),
                        completedPomodoros = o.optInt("completedPomodoros", 0),
                        scheduledTimeEpochMillis = o.optLong("scheduledTimeEpochMillis").takeIf { !o.isNull("scheduledTimeEpochMillis") },
                        recurrenceRule = o.optString("recurrenceRule", StudyTaskEntity.RECURRENCE_DAILY),
                        customDaysMask = o.optInt("customDaysMask", 0),
                        isCompleted = o.optBoolean("isCompleted", false),
                        completedAtEpochMillis = o.optLong("completedAtEpochMillis").takeIf { !o.isNull("completedAtEpochMillis") },
                        spacedRepetitionStage = o.optInt("spacedRepetitionStage", 0),
                        nextReviewEpochMillis = o.optLong("nextReviewEpochMillis").takeIf { !o.isNull("nextReviewEpochMillis") }
                    )
                )
            }
            if (tasks.isNotEmpty()) {
                db.studyTaskDao().insertTasks(tasks)
                importedCount += tasks.size
            }
        }

        root.optJSONArray("flashcards")?.let { arr ->
            val cards = mutableListOf<FlashcardEntity>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                cards.add(
                    FlashcardEntity(
                        id = 0L,
                        subjectTag = o.optString("subjectTag", "General"),
                        question = o.getString("question"),
                        answer = o.getString("answer"),
                        distractor1 = o.optString("distractor1", "None of the above"),
                        distractor2 = o.optString("distractor2", "Undefined"),
                        distractor3 = o.optString("distractor3", "Not applicable"),
                        easeFactor = o.optDouble("easeFactor", 2.5).toFloat(),
                        intervalDays = o.optInt("intervalDays", 0),
                        dueEpochMillis = o.optLong("dueEpochMillis", System.currentTimeMillis())
                    )
                )
            }
            if (cards.isNotEmpty()) {
                db.flashcardDao().insertFlashcards(cards)
                importedCount += cards.size
            }
        }

        root.optJSONArray("appRules")?.let { arr ->
            val rules = mutableListOf<AppRuleEntity>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                rules.add(
                    AppRuleEntity(
                        packageName = o.getString("packageName"),
                        appName = o.optString("appName", o.getString("packageName")),
                        ruleType = o.optString("ruleType", AppRuleEntity.RULE_ALLOW),
                        dailyQuotaMinutes = o.optInt("dailyQuotaMinutes", 0),
                        usedTodayMinutes = o.optInt("usedTodayMinutes", 0),
                        scrollThresholdSeconds = o.optInt("scrollThresholdSeconds", 45)
                    )
                )
            }
            if (rules.isNotEmpty()) {
                db.appRuleDao().upsertRules(rules)
                importedCount += rules.size
            }
        }

        return importedCount
    }

    suspend fun exportSessionsCsv(db: FocusShieldDatabase): String {
        val sb = StringBuilder()
        sb.appendLine("id,subjectTag,mode,plannedDurationSec,actualDurationSec,startTimeEpochMillis,endTimeEpochMillis,status,blockedAttemptsCount")
        db.focusSessionDao().getAllSessions().forEach { s ->
            val safeSubject = s.subjectTag.replace(",", " ")
            sb.appendLine(
                "${s.id},$safeSubject,${s.mode},${s.plannedDurationSec},${s.actualDurationSec},${s.startTimeEpochMillis},${s.endTimeEpochMillis},${s.status},${s.blockedAttemptsCount}"
            )
        }
        return sb.toString()
    }
}
