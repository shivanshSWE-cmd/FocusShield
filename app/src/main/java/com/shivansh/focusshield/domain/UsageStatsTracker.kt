package com.shivansh.focusshield.domain

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import java.time.LocalDate
import java.time.ZoneId

data class DailyUsageSummary(
    val hasUsagePermission: Boolean,
    val totalPhoneScreenMinutes: Int,
    val totalScrollingMinutes: Int,
    val topAppUsageMinutes: List<Pair<String, Int>>
)

/**
 * Computes accurate daily phone screen time & social/scroll app time using UsageStatsManager.
 */
object UsageStatsTracker {

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun collectTodayUsage(
        context: Context,
        monitoredPackages: Set<String>
    ): DailyUsageSummary {
        if (!hasUsageAccess(context)) {
            return DailyUsageSummary(
                hasUsagePermission = false,
                totalPhoneScreenMinutes = 0,
                totalScrollingMinutes = 0,
                topAppUsageMinutes = emptyList()
            )
        }

        val usm = context.getSystemService(UsageStatsManager::class.java)
            ?: return DailyUsageSummary(false, 0, 0, emptyList())

        val now = System.currentTimeMillis()
        val startOfDay = LocalDate.now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        val events = usm.queryEvents(startOfDay, now)
        val event = UsageEvents.Event()
        val activeStartByPkg = mutableMapOf<String, Long>()
        val durationMsByPkg = mutableMapOf<String, Long>()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (isIgnoredSystemPackage(pkg)) continue

            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (!activeStartByPkg.containsKey(pkg)) {
                        activeStartByPkg[pkg] = event.timeStamp
                    }
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val started = activeStartByPkg.remove(pkg)
                    if (started != null && event.timeStamp >= started) {
                        val delta = (event.timeStamp - started).coerceAtMost(4L * 3600L * 1000L)
                        durationMsByPkg[pkg] = (durationMsByPkg[pkg] ?: 0L) + delta
                    }
                }
            }
        }

        // Close any currently open foreground app up to now
        activeStartByPkg.forEach { (pkg, started) ->
            if (now > started) {
                val delta = (now - started).coerceAtMost(2L * 3600L * 1000L)
                durationMsByPkg[pkg] = (durationMsByPkg[pkg] ?: 0L) + delta
            }
        }

        val totalScreenMin = (durationMsByPkg.values.sum() / 60_000L).toInt()
        val scrollTargetSet = monitoredPackages + CallAndAppWhitelistPolicy.DEFAULT_MONITORED_SCROLL_PACKAGES.keys
        val totalScrollMin = (durationMsByPkg.filterKeys { it in scrollTargetSet }.values.sum() / 60_000L).toInt()

        val pm = context.packageManager
        val topApps = durationMsByPkg.entries
            .filter { it.value >= 60_000L }
            .sortedByDescending { it.value }
            .take(5)
            .map { (pkg, ms) ->
                val label = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg)
                label to (ms / 60_000L).toInt()
            }

        return DailyUsageSummary(
            hasUsagePermission = true,
            totalPhoneScreenMinutes = totalScreenMin,
            totalScrollingMinutes = totalScrollMin,
            topAppUsageMinutes = topApps
        )
    }

    fun getAppUsedMinutesToday(context: Context, targetPackage: String): Int {
        if (!hasUsageAccess(context)) return 0
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return 0
        val now = System.currentTimeMillis()
        val startOfDay = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val events = usm.queryEvents(startOfDay, now)
        val event = UsageEvents.Event()
        var started: Long? = null
        var totalMs = 0L

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.packageName != targetPackage) continue
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> if (started == null) started = event.timeStamp
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val s = started
                    if (s != null && event.timeStamp >= s) {
                        totalMs += (event.timeStamp - s).coerceAtMost(4L * 3600L * 1000L)
                    }
                    started = null
                }
            }
        }
        val activeStart = started
        if (activeStart != null && now > activeStart) {
            totalMs += (now - activeStart).coerceAtMost(2L * 3600L * 1000L)
        }
        return (totalMs / 60_000L).toInt()
    }

    private fun isIgnoredSystemPackage(pkg: String): Boolean =
        pkg == "com.android.systemui" ||
            pkg.contains("launcher", ignoreCase = true) ||
            pkg == "com.sec.android.app.launcher"
}
