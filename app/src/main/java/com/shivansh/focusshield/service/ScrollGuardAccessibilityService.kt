package com.shivansh.focusshield.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.shivansh.focusshield.FocusShieldApp
import com.shivansh.focusshield.data.local.FocusSessionEntity
import com.shivansh.focusshield.data.local.FocusShieldPreferences
import com.shivansh.focusshield.data.local.MonitoredAppEntity
import com.shivansh.focusshield.data.local.PreferencesManager
import com.shivansh.focusshield.data.local.ScheduledWindowEntity
import com.shivansh.focusshield.domain.CallAndAppWhitelistPolicy
import com.shivansh.focusshield.domain.LockEngine
import com.shivansh.focusshield.domain.UsageStatsTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.LocalTime

/**
 * Anti-Hook Enforcement Service:
 * - Intercepts tracked short-form video feeds (Instagram Reels, YouTube Shorts, TikTok,
 *   Snapchat Spotlight) with a 4-second Mindful Pause breathing gate before entry.
 * - Normal messaging, YouTube Search, and long-form videos stay 100% uninterrupted.
 * - Shows a calm-shifting continuous scroll HUD pill, escalating into a 12-minute lock when
 *   continuous scroll duration or rapid swipe thresholds are crossed.
 * - Enforces daily Minute/Open Caps and Scheduled Block Windows per monitored app.
 * - Always allows phone calls and strictly 1 user-customizable utility app (via corner pill).
 * - Blocks Settings / Accessibility / Date & Time tampering during active sessions & Beast Mode.
 */
class ScrollGuardAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())

    @Volatile
    private var cachedPrefs = FocusShieldPreferences()

    @Volatile
    private var monitoredAppsMap: Map<String, MonitoredAppEntity> = emptyMap()

    @Volatile
    private var enabledWindows: List<ScheduledWindowEntity> = emptyList()

    @Volatile
    private var allowedCallPackages: Set<String> = emptySet()

    // Foreground app tracking for Daily Open Count & Cap checks
    private var lastForegroundPkg: String? = null
    private var lastCapCheckElapsedMs: Long = 0L

    // Short-form vertical video session tracking
    private var activeShortFeedPkg: String? = null
    private var shortFeedStartElapsedMs: Long = 0L
    private var lastShortFeedSeenElapsedMs: Long = 0L
    private var lastSwipeRecordedElapsedMs: Long = 0L
    private val swipeTimestampsMs = ArrayDeque<Long>()

    // Mindful Pause 3-minute bypass grace per package after 4-sec hold
    private val pauseBypassUntilByPkg = mutableMapOf<String, Long>()
    private var lastInterventionElapsedMs: Long = 0L

    private lateinit var reelsCounterOverlay: ReelsCounterOverlay
    private lateinit var mindfulPauseOverlay: MindfulPauseOverlay

    private val dwellCheckRunnable = object : Runnable {
        override fun run() {
            val pkg = activeShortFeedPkg ?: return
            val prefs = cachedPrefs
            if (prefs.isLockActive()) {
                resetShortFeedTracking()
                return
            }
            if (mindfulPauseOverlay.isShowing) {
                handler.postDelayed(this, DWELL_POLL_INTERVAL_MS)
                return
            }

            val nowElapsed = SystemClock.elapsedRealtime()
            val root = rootInActiveWindow
            val rootPkg = root?.packageName?.toString()
            val limitMs = (prefs.continuousScrollThresholdSec.coerceIn(30, 300)) * 1000L

            if (rootPkg == pkg && ShortsDetector.isShortFormFeedActive(pkg, root)) {
                lastShortFeedSeenElapsedMs = nowElapsed
                val continuousMs = nowElapsed - shortFeedStartElapsedMs
                reelsCounterOverlay.updateAndShow(
                    sessionSwipes = swipeTimestampsMs.size.coerceAtLeast(1),
                    sessionSeconds = (continuousMs / 1000L).toInt(),
                    dailyReels = prefs.effectiveReelsToday().coerceAtLeast(1),
                    thresholdSeconds = prefs.continuousScrollThresholdSec
                )
                if (continuousMs > limitMs) {
                    triggerDoomscrollLock(nowElapsed)
                    return
                }
                handler.postDelayed(this, DWELL_POLL_INTERVAL_MS)
            } else if (nowElapsed - lastShortFeedSeenElapsedMs > SHORT_FEED_EXIT_GRACE_MS) {
                resetShortFeedTracking()
            } else {
                handler.postDelayed(this, DWELL_POLL_INTERVAL_MS)
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        reelsCounterOverlay = ReelsCounterOverlay(this)
        mindfulPauseOverlay = MindfulPauseOverlay(
            context = this,
            onReturnToFocus = {
                resetShortFeedTracking()
                performGlobalAction(GLOBAL_ACTION_HOME)
                val app = applicationContext as? FocusShieldApp ?: return@MindfulPauseOverlay
                serviceScope.launch {
                    app.container.lockEngine.recordMindfulPauseResisted()
                }
            },
            onProceedAfterGate = { pkg, solvedDomain, latencyMs ->
                val nowElapsed = SystemClock.elapsedRealtime()
                pauseBypassUntilByPkg[pkg] = nowElapsed + MINDFUL_PAUSE_BYPASS_GRACE_MS
                if (solvedDomain != null && latencyMs != null) {
                    val app = applicationContext as? FocusShieldApp
                    serviceScope.launch {
                        app?.container?.lockEngine?.recordCognitiveAttempt(
                            domain = solvedDomain,
                            difficultyTier = 2,
                            isCorrect = true,
                            reactionLatencyMs = latencyMs,
                            awardXp = 25
                        )
                    }
                }
                // Start fresh scroll counter window from this conscious proceed
                shortFeedStartElapsedMs = nowElapsed
                lastShortFeedSeenElapsedMs = nowElapsed
                lastSwipeRecordedElapsedMs = nowElapsed
                swipeTimestampsMs.clear()
                swipeTimestampsMs.addLast(nowElapsed)
                handler.removeCallbacks(dwellCheckRunnable)
                handler.postDelayed(dwellCheckRunnable, DWELL_POLL_INTERVAL_MS)
            }
        )

        allowedCallPackages = CallAndAppWhitelistPolicy.resolveAllowedCallPackages(this)
        val app = applicationContext as? FocusShieldApp ?: return

        serviceScope.launch {
            app.container.lockEngine.preferencesFlow.collect { prefs ->
                cachedPrefs = prefs
            }
        }

        serviceScope.launch {
            app.container.database.monitoredAppDao().observeAllApps().collect { apps ->
                monitoredAppsMap = apps.filter { it.isMonitored }.associateBy { it.packageName }
            }
        }

        serviceScope.launch {
            app.container.database.scheduledWindowDao().observeAllWindows().collect { windows ->
                enabledWindows = windows.filter { it.isEnabled }
            }
        }

        serviceScope.launch(Dispatchers.IO) {
            val snapshot = app.container.lockEngine.getSnapshot()
            if (snapshot.isLockActive()) {
                FocusLockForegroundService.resumeIfActive(this@ScrollGuardAccessibilityService)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val safeEvent = event ?: return
        val pkg = safeEvent.packageName?.toString() ?: return

        if (isTransientSystemOrIme(pkg)) return

        val prefs = cachedPrefs
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()

        // Never block FocusShield itself
        if (pkg == applicationContext.packageName) {
            lastForegroundPkg = pkg
            resetShortFeedTracking()
            return
        }

        // 1. Active Session / Beast Mode / 12-Min Lock Enforcement
        if (prefs.isLockActive(nowWall)) {
            if (mindfulPauseOverlay.isShowing) mindfulPauseOverlay.hide()

            // Phone Calls Always Allowed
            if (pkg in allowedCallPackages) {
                FocusLockForegroundService.hideOverlayForCall(this)
                return
            }

            // Strictly ONE Customizable Allowed Utility App -> collapse overlay to corner pill
            if (prefs.allowedSingleAppPackage.isNotBlank() && pkg == prefs.allowedSingleAppPackage) {
                FocusLockForegroundService.collapseToPill(this)
                return
            }

            // Mensa 25-minute Challenge Shield -> keep browser custom tab open cleanly
            if (prefs.isMensaSessionActive(nowWall) && isBrowserPackage(pkg)) {
                FocusLockForegroundService.collapseToPill(this)
                return
            }

            // Home Launcher stays responsive so user can reach calls or FocusShield
            if (isHomeLauncher(pkg)) {
                return
            }

            // Anti-Bypass: Block App Info / Accessibility / Date & Time tampering
            if (isProtectedSettingsScreen(pkg, safeEvent)) {
                performGlobalAction(GLOBAL_ACTION_BACK)
                enforceFullLockOverlay(nowElapsed)
                return
            }

            enforceFullLockOverlay(nowElapsed)
            return
        }

        // Track window foreground transitions for Scheduled Block Windows + App Open Caps
        if (safeEvent.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            pkg != lastForegroundPkg &&
            !isHomeLauncher(pkg)
        ) {
            lastForegroundPkg = pkg
            if (pkg in monitoredAppsMap) {
                if (checkScheduledWindowLock(pkg, nowElapsed)) return
                checkAppCapsOnOpen(pkg, nowElapsed)
            }
        }

        // 2. Unlocked State — Conditional Short-Form Feed Guard
        val appRule = monitoredAppsMap[pkg]
        if (!prefs.shortFormDetectorEnabled || appRule == null) {
            if (safeEvent.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                resetShortFeedTracking()
            }
            return
        }

        val root = rootInActiveWindow
        val inShortFeed = ShortsDetector.isShortFormFeedActive(pkg, root)

        if (!inShortFeed) {
            if (safeEvent.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                resetShortFeedTracking()
            }
            return
        }

        // Inside vertical short-form feed (Reels / Shorts / TikTok / Spotlight)
        val isNewFeedSession = activeShortFeedPkg != pkg || shortFeedStartElapsedMs == 0L ||
            (nowElapsed - lastShortFeedSeenElapsedMs) > SHORT_FEED_EXIT_GRACE_MS

        if (isNewFeedSession) {
            activeShortFeedPkg = pkg
            shortFeedStartElapsedMs = nowElapsed
            lastShortFeedSeenElapsedMs = nowElapsed
            swipeTimestampsMs.clear()
            swipeTimestampsMs.addLast(nowElapsed)
            lastSwipeRecordedElapsedMs = nowElapsed

            serviceScope.launch {
                val container = (applicationContext as? FocusShieldApp)?.container ?: return@launch
                container.lockEngine.recordReelOpenedToday()

                // Present Mindful Pause / Cognitive Gate unless within conscious 3-min bypass window
                val bypassUntil = pauseBypassUntilByPkg[pkg] ?: 0L
                val showGate = (cachedPrefs.mindfulPauseEnabled || cachedPrefs.cognitiveGateEnabled) &&
                    nowElapsed > bypassUntil &&
                    !mindfulPauseOverlay.isShowing
                if (showGate) {
                    val dailyReels = container.lockEngine.getSnapshot().effectiveReelsToday().coerceAtLeast(1)
                    mindfulPauseOverlay.show(
                        packageName = pkg,
                        appLabel = shortFeedLabel(pkg, appRule.appName),
                        reelsToday = dailyReels,
                        requireCognitivePuzzle = cachedPrefs.cognitiveGateEnabled
                    )
                }
            }
            handler.removeCallbacks(dwellCheckRunnable)
            handler.postDelayed(dwellCheckRunnable, DWELL_POLL_INTERVAL_MS)
        }

        if (mindfulPauseOverlay.isShowing) {
            return
        }

        lastShortFeedSeenElapsedMs = nowElapsed

        // Count consecutive vertical swipes inside 2-minute window
        val isSwipeEvent = safeEvent.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED ||
            (safeEvent.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED && isSwipeContainer(safeEvent))

        if (!isNewFeedSession && isSwipeEvent && (nowElapsed - lastSwipeRecordedElapsedMs) >= SWIPE_DEBOUNCE_MS) {
            lastSwipeRecordedElapsedMs = nowElapsed
            swipeTimestampsMs.addLast(nowElapsed)
            while (swipeTimestampsMs.isNotEmpty() &&
                (nowElapsed - swipeTimestampsMs.first()) > SWIPE_WINDOW_MS
            ) {
                swipeTimestampsMs.removeFirst()
            }
            serviceScope.launch {
                (applicationContext as? FocusShieldApp)?.container?.lockEngine?.recordReelOpenedToday()
            }
        }

        val continuousDurationMs = nowElapsed - shortFeedStartElapsedMs
        val limitMs = (prefs.continuousScrollThresholdSec.coerceIn(30, 300)) * 1000L

        reelsCounterOverlay.updateAndShow(
            sessionSwipes = swipeTimestampsMs.size,
            sessionSeconds = (continuousDurationMs / 1000L).toInt(),
            dailyReels = prefs.effectiveReelsToday().coerceAtLeast(swipeTimestampsMs.size),
            thresholdSeconds = prefs.continuousScrollThresholdSec
        )

        if (continuousDurationMs > limitMs ||
            swipeTimestampsMs.size > DOOMSCROLL_SWIPE_LIMIT
        ) {
            triggerDoomscrollLock(nowElapsed)
        }
    }

    private fun checkScheduledWindowLock(pkg: String, nowElapsed: Long): Boolean {
        val nowTime = LocalTime.now()
        val minuteOfDay = nowTime.hour * 60 + nowTime.minute
        val window = enabledWindows.firstOrNull { it.isActiveNow(minuteOfDay) } ?: return false
        if (nowElapsed - lastInterventionElapsedMs < INTERVENTION_DEBOUNCE_MS) return true

        lastInterventionElapsedMs = nowElapsed
        resetShortFeedTracking()
        performGlobalAction(GLOBAL_ACTION_HOME)
        FocusLockForegroundService.startLock(
            context = this,
            triggerSource = "SCHEDULED_WINDOW",
            durationSec = PreferencesManager.LOCK_DURATION_SEC,
            sessionMode = FocusSessionEntity.MODE_SCHEDULED_WINDOW,
            beastMode = window.strictBeastMode,
            explicitTaskTitle = "${window.label} (${window.formattedRange()})",
            showOverlayImmediately = true
        )
        return true
    }

    private fun checkAppCapsOnOpen(pkg: String, nowElapsed: Long) {
        if (nowElapsed - lastCapCheckElapsedMs < 2_500L) return
        lastCapCheckElapsedMs = nowElapsed
        val app = applicationContext as? FocusShieldApp ?: return
        val rule = monitoredAppsMap[pkg] ?: return

        serviceScope.launch(Dispatchers.IO) {
            val usedMins = UsageStatsTracker.getAppUsedMinutesToday(this@ScrollGuardAccessibilityService, pkg)
            val result = app.container.lockEngine.recordMonitoredAppOpenAndCheckCap(pkg, usedMins)
            if (result != LockEngine.AppCapCheckResult.ALLOWED) {
                val reasonTitle = if (result == LockEngine.AppCapCheckResult.MINUTE_CAP_EXCEEDED) {
                    "${rule.appName} daily ${rule.dailyMinuteCap}m limit reached"
                } else {
                    "${rule.appName} daily ${rule.dailyOpenCap} opens limit reached"
                }
                handler.post {
                    resetShortFeedTracking()
                    performGlobalAction(GLOBAL_ACTION_HOME)
                    FocusLockForegroundService.startLock(
                        context = this@ScrollGuardAccessibilityService,
                        triggerSource = "APP_CAP",
                        durationSec = PreferencesManager.LOCK_DURATION_SEC,
                        sessionMode = FocusSessionEntity.MODE_APP_CAP,
                        explicitTaskTitle = reasonTitle,
                        showOverlayImmediately = true
                    )
                }
            }
        }
    }

    private fun shortFeedLabel(pkg: String, fallback: String): String = when {
        pkg.contains("instagram", ignoreCase = true) -> "Reels"
        pkg.contains("youtube", ignoreCase = true) -> "Shorts"
        pkg.contains("snapchat", ignoreCase = true) -> "Spotlight"
        else -> fallback
    }

    private fun triggerDoomscrollLock(nowElapsed: Long) {
        resetShortFeedTracking()
        lastInterventionElapsedMs = nowElapsed
        performGlobalAction(GLOBAL_ACTION_HOME)
        FocusLockForegroundService.startLock(
            context = this,
            triggerSource = "AUTO_DOOMSCROLL",
            durationSec = PreferencesManager.LOCK_DURATION_SEC,
            sessionMode = FocusSessionEntity.MODE_AUTO_DOOMSCROLL,
            showOverlayImmediately = true
        )
    }

    private fun enforceFullLockOverlay(nowElapsed: Long) {
        if (nowElapsed - lastInterventionElapsedMs < INTERVENTION_DEBOUNCE_MS) return
        lastInterventionElapsedMs = nowElapsed
        performGlobalAction(GLOBAL_ACTION_HOME)
        FocusLockForegroundService.showFullOverlay(this)
        val app = applicationContext as? FocusShieldApp ?: return
        serviceScope.launch {
            app.container.lockEngine.recordBlockedAttempt()
        }
    }

    private fun isSwipeContainer(event: AccessibilityEvent): Boolean {
        val cls = event.className?.toString().orEmpty()
        return cls.contains("ViewPager", ignoreCase = true) ||
            cls.contains("RecyclerView", ignoreCase = true)
    }

    private fun isProtectedSettingsScreen(pkg: String, event: AccessibilityEvent): Boolean {
        if (pkg == "com.samsung.accessibility") return true
        if (pkg !in PROTECTED_SETTINGS_PACKAGES) return false

        val cls = event.className?.toString().orEmpty()
        if (cls.contains("Accessibility", ignoreCase = true) ||
            cls.contains("InstalledAppDetails", ignoreCase = true) ||
            cls.contains("DateTimeSettings", ignoreCase = true)
        ) {
            val root = rootInActiveWindow ?: return true
            return containsKeyword(root, PROTECTED_KEYWORDS)
        }

        val root = rootInActiveWindow ?: return false
        return containsKeyword(root, STRICT_KEYWORDS)
    }

    private fun containsKeyword(root: AccessibilityNodeInfo, keywords: List<String>): Boolean {
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.add(root to 0)
        var count = 0
        while (queue.isNotEmpty() && count < 80) {
            val (node, depth) = queue.removeFirst()
            count++
            val t = node.text?.toString().orEmpty()
            val d = node.contentDescription?.toString().orEmpty()
            if (keywords.any { t.contains(it, true) || d.contains(it, true) }) return true
            if (depth < 10) {
                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { queue.add(it to (depth + 1)) }
                }
            }
        }
        return false
    }

    private fun isTransientSystemOrIme(pkg: String): Boolean =
        pkg == "com.android.systemui" ||
            pkg.contains("inputmethod", ignoreCase = true) ||
            pkg.contains("honeyboard", ignoreCase = true) ||
            pkg.contains("gboard", ignoreCase = true) ||
            pkg == "com.samsung.android.app.cocktailbarservice"

    private fun isHomeLauncher(pkg: String): Boolean =
        pkg.contains("launcher", ignoreCase = true) ||
            pkg == "com.sec.android.app.launcher"

    private fun isBrowserPackage(pkg: String): Boolean =
        pkg == "com.android.chrome" ||
            pkg == "com.sec.android.app.sbrowser" ||
            pkg.contains("browser", ignoreCase = true) ||
            pkg.contains("firefox", ignoreCase = true) ||
            pkg.contains("brave", ignoreCase = true) ||
            pkg.contains("opera", ignoreCase = true) ||
            pkg.contains("emmx", ignoreCase = true)

    private fun resetShortFeedTracking() {
        handler.removeCallbacks(dwellCheckRunnable)
        if (::reelsCounterOverlay.isInitialized) {
            reelsCounterOverlay.hide()
        }
        if (::mindfulPauseOverlay.isInitialized) {
            mindfulPauseOverlay.hide()
        }
        activeShortFeedPkg = null
        shortFeedStartElapsedMs = 0L
        lastShortFeedSeenElapsedMs = 0L
        swipeTimestampsMs.clear()
    }

    override fun onInterrupt() {
        resetShortFeedTracking()
    }

    override fun onDestroy() {
        handler.removeCallbacks(dwellCheckRunnable)
        if (::reelsCounterOverlay.isInitialized) {
            reelsCounterOverlay.release()
        }
        if (::mindfulPauseOverlay.isInitialized) {
            mindfulPauseOverlay.release()
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val SWIPE_WINDOW_MS = 120_000L
        private const val DOOMSCROLL_SWIPE_LIMIT = 8
        private const val SWIPE_DEBOUNCE_MS = 1_400L
        private const val SHORT_FEED_EXIT_GRACE_MS = 10_000L
        private const val DWELL_POLL_INTERVAL_MS = 2_000L
        private const val INTERVENTION_DEBOUNCE_MS = 850L
        private const val MINDFUL_PAUSE_BYPASS_GRACE_MS = 3 * 60_000L

        private val PROTECTED_SETTINGS_PACKAGES = setOf(
            "com.android.settings",
            "com.google.android.packageinstaller",
            "com.samsung.android.packageinstaller"
        )

        private val STRICT_KEYWORDS = listOf(
            "FocusShield",
            "FocusShield Calm Guard",
            "Date and time",
            "Set time"
        )

        private val PROTECTED_KEYWORDS = listOf(
            "FocusShield",
            "Accessibility",
            "Force stop",
            "Uninstall",
            "Installed apps",
            "Installed services",
            "Date and time"
        )

        fun isServiceEnabled(context: Context): Boolean {
            val expected = ComponentName(context, ScrollGuardAccessibilityService::class.java)
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabled.split(':')
                .mapNotNull { ComponentName.unflattenFromString(it) }
                .any { it == expected }
        }
    }
}
