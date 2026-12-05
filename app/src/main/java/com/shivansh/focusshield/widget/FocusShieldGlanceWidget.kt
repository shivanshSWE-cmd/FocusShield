package com.shivansh.focusshield.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.shivansh.focusshield.FocusShieldApp
import com.shivansh.focusshield.MainActivity
import com.shivansh.focusshield.data.local.FocusSessionEntity
import com.shivansh.focusshield.service.FocusLockForegroundService
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class FocusShieldWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FocusShieldGlanceWidget()
}

class Lock12mWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        FocusLockForegroundService.startSession(
            context = context,
            mode = FocusSessionEntity.MODE_ANTI_SCROLL_LOCK,
            durationMinutes = 12,
            triggerSource = "GLANCE_WIDGET",
            showOverlayImmediately = false
        )
        FocusShieldGlanceWidget().update(context, glanceId)
    }
}

/**
 * Module D3: True AMOLED Black One UI Home Screen Glance Widget.
 * Displays Today's Focused Hours, Active Streak, Next Study Task, and 1-tap "Lock 12m".
 */
class FocusShieldGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as FocusShieldApp
        val db = app.container.database
        val todayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val sessions = db.focusSessionDao().getAllSessions()
        val todaySec = sessions
            .filter { it.startTimeEpochMillis >= todayStart && it.status == FocusSessionEntity.STATUS_COMPLETED }
            .sumOf { it.actualDurationSec }
        val focusedHoursText = String.format(Locale.US, "%.1fh", todaySec / 3600f)

        val completedDays = sessions
            .filter { it.status == FocusSessionEntity.STATUS_COMPLETED }
            .map {
                java.time.Instant.ofEpochMilli(it.startTimeEpochMillis)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
            }
            .toSet()

        var streak = 0
        var cursor = LocalDate.now()
        while (cursor in completedDays) {
            streak++
            cursor = cursor.minusDays(1)
        }

        val nextTask = db.studyTaskDao().getNextPendingTask()
        val nextTaskText = nextTask?.let { "[${it.subjectTag}] ${it.title}" } ?: "All tasks complete"
        val prefs = app.container.lockEngine.getSnapshot()
        val remaining = prefs.remainingMillis()

        provideContent {
            WidgetContent(
                focusedHoursText = focusedHoursText,
                streakDays = streak,
                nextTaskText = nextTaskText,
                activeRemainingMillis = remaining
            )
        }
    }

    @Composable
    private fun WidgetContent(
        focusedHoursText: String,
        streakDays: Int,
        nextTaskText: String,
        activeRemainingMillis: Long
    ) {
        val pitchBlack = ColorProvider(Color(0xFF000000))
        val neonGreen = ColorProvider(Color(0xFF00E676))
        val electricCyan = ColorProvider(Color(0xFF00B0FF))
        val crimson = ColorProvider(Color(0xFFFF1744))
        val textWhite = ColorProvider(Color(0xFFF0F6FC))
        val textMuted = ColorProvider(Color(0xFF8B949E))
        val black = ColorProvider(Color(0xFF000000))

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(pitchBlack)
                .cornerRadius(16.dp)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "FOCUSSHIELD",
                    style = TextStyle(color = neonGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = "$focusedHoursText • ${streakDays}d streak",
                    style = TextStyle(color = electricCyan, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                )
            }

            Spacer(modifier = GlanceModifier.height(6.dp))

            Text(
                text = nextTaskText,
                maxLines = 1,
                style = TextStyle(color = textWhite, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            )

            Spacer(modifier = GlanceModifier.height(10.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (activeRemainingMillis > 0L) {
                    Text(
                        text = "LOCKED ${FocusLockForegroundService.formatMillis(activeRemainingMillis)}",
                        style = TextStyle(color = crimson, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    )
                } else {
                    Text(
                        text = "Shield Ready",
                        style = TextStyle(color = textMuted, fontSize = 12.sp)
                    )
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                Button(
                    text = if (activeRemainingMillis > 0L) "Open" else "Lock 12m",
                    onClick = if (activeRemainingMillis > 0L) {
                        actionStartActivity<MainActivity>()
                    } else {
                        actionRunCallback<Lock12mWidgetAction>()
                    },
                    colors = ButtonDefaults.buttonColors(
                        backgroundColor = neonGreen,
                        contentColor = black
                    )
                )
            }
        }
    }

    companion object {
        suspend fun refreshAll(context: Context) {
            val manager = GlanceAppWidgetManager(context)
            val ids = manager.getGlanceIds(FocusShieldGlanceWidget::class.java)
            ids.forEach { glanceId ->
                FocusShieldGlanceWidget().update(context, glanceId)
            }
        }
    }
}
