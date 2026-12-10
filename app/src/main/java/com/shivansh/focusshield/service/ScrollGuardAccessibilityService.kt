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
import com.shivansh.focusshield.data.local.FocusShieldPreferences
import com.shivansh.focusshield.domain.CallAndAppWhitelistPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Smart Conditional Reels/Shorts Doomscroll Guard & Single-App / Phone Call Enforcer.
 *
 * - Never blocks YouTube or Instagram on launch.
 * - Normal YouTube long-form videos, search, and Instagram DMs stay 100% uninterrupted.
 * - Triggers 12-Minute Lock ONLY if the user continuously doomscrolls Shorts/Reels for >90s
 *   OR swipes >8 consecutive Shorts/Reels within a 2-minute window.
 * - Always allows phone calls; allows strictly 1 chosen non-scrolling utility app (collapsing
 *   lock overlay into a small corner pill while inside that app).
 */
class ScrollGuardAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())

    @Volatile
    private var cachedPrefs = FocusShieldPreferences()

    @Volatile
    private var monitoredPackages: Set<String> = emptySet()

    @Volatile
    private var allowedCallPackages: Set<String> = emptySet()

    // Conditional Reels/Shorts doomscroll session state
    private var activeShortFeedPkg: String? = null
    private var shortFeedStartElapsedMs: Long = 0L
    private var lastShortFeedSeenElapsedMs: Long = 0L
    private var lastSwipeRecordedElapsedMs: Long = 0L
    private val swipeTimestampsMs = ArrayDeque<Long>()

    private var lastInterventionElapsedMs: Long = 0L
    private lateinit var reelsCounterOverlay: ReelsCounterOverlay

    private val dwellCheckRunnable = object : Runnable {
        override fun run() {
            val pkg = activeShortFeedPkg ?: return
            val prefs = cachedPrefs
            if (prefs.isLockActive()) {
                resetShortFeedTracking()
                return
            }

            val nowElapsed = SystemClock.elapsedRealtime()
            val root = rootInActiveWindow
            val rootPkg = root?.packageName?.toString()
            if (rootPkg == pkg && ShortsDetector.isShortFormFeedActive(pkg, root)) {
                lastShortFeedSeenElapsedMs = nowElapsed
                val continuousMs = nowElapsed - shortFeedStartElapsedMs
                reelsCounterOverlay.updateAndShow(
                    sessionSwipes = swipeTimestampsMs.size.coerceAtLeast(1),
                    sessionSeconds = (continuousMs / 1000L).toInt(),
                    dailyReels = prefs.effectiveReelsToday().coerceAtLeast(1)
                )
                if (continuousMs > DOOMSCROLL_TIME_LIMIT_MS) {
                    triggerDoomscrollLock(pkg, nowElapsed)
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
        allowedCallPackages = CallAndAppWhitelistPolicy.resolveAllowedCallPackages(this)
        val app = applicationContext as? FocusShieldApp ?: return

        serviceScope.launch {
            app.container.lockEngine.preferencesFlow.collect { prefs ->
                cachedPrefs = prefs
            }
        }

        serviceScope.launch {
            app.container.database.monitoredAppDao().observeAllApps().collect { apps ->
                monitoredPackages = apps.filter { it.isMonitored }.map { it.packageName }.toSet()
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
            resetShortFeedTracking()
            return
        }

        // 1. Active 12-Min Lock Enforcement
        if (prefs.isLockActive(nowWall)) {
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

            // Home Launcher allowed so user can reach FocusShield or their 1 allowed app
            if (isHomeLauncher(pkg)) {
                return
            }

            // Anti-Bypass: Block App Info / Accessibility / Date & Time tampering
            if (isProtectedSettingsScreen(pkg, safeEvent)) {
                performGlobalAction(GLOBAL_ACTION_BACK)
                enforceFullLockOverlay(nowElapsed)
                return
            }

            // Any other non-call, non-allowed app immediately restores full-screen lock overlay
            enforceFullLockOverlay(nowElapsed)
            return
        }

        // 2. Unlocked State — Conditional Reels/Shorts Doomscroll Guard
        if (pkg !in monitoredPackages) {
            if (safeEvent.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                resetShortFeedTracking()
            }
            return
        }

        val root = rootInActiveWindow
        val inShortFeed = ShortsDetector.isShortFormFeedActive(pkg, root)

        if (!inShortFeed) {
            // Immediately allow normal long-form videos, YouTube search, or Instagram DMs uninterrupted
            if (safeEvent.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                resetShortFeedTracking()
            }
            return
        }

        // Actively inside Reels / Shorts vertical feed
        val isNewFeedSession = activeShortFeedPkg != pkg || shortFeedStartElapsedMs == 0L ||
            (nowElapsed - lastShortFeedSeenElapsedMs) > SHORT_FEED_EXIT_GRACE_MS
        if (isNewFeedSession) {
            activeShortFeedPkg = pkg
            shortFeedStartElapsedMs = nowElapsed
            swipeTimestampsMs.clear()
            // Count the initial Reel/Short opened on entry
            swipeTimestampsMs.addLast(nowElapsed)
            lastSwipeRecordedElapsedMs = nowElapsed
            serviceScope.launch {
                (applicationContext as? FocusShieldApp)?.container?.preferencesManager?.incrementDailyReelsCount()
            }
            handler.removeCallbacks(dwellCheckRunnable)
            handler.postDelayed(dwellCheckRunnable, DWELL_POLL_INTERVAL_MS)
        }
        lastShortFeedSeenElapsedMs = nowElapsed

        // Track swipes within 2-minute window (> 8 consecutive Shorts/Reels)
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
                (applicationContext as? FocusShieldApp)?.container?.preferencesManager?.incrementDailyReelsCount()
            }
        }

        val continuousDurationMs = nowElapsed - shortFeedStartElapsedMs
        reelsCounterOverlay.updateAndShow(
            sessionSwipes = swipeTimestampsMs.size,
            sessionSeconds = (continuousDurationMs / 1000L).toInt(),
            dailyReels = prefs.effectiveReelsToday().coerceAtLeast(swipeTimestampsMs.size)
        )
        if (continuousDurationMs > DOOMSCROLL_TIME_LIMIT_MS ||
            swipeTimestampsMs.size > DOOMSCROLL_SWIPE_LIMIT
        ) {
            triggerDoomscrollLock(pkg, nowElapsed)
        }
    }

    private fun triggerDoomscrollLock(pkg: String, nowElapsed: Long) {
        resetShortFeedTracking()
        lastInterventionElapsedMs = nowElapsed
        performGlobalAction(GLOBAL_ACTION_HOME)
        FocusLockForegroundService.startLock(
            context = this,
            triggerSource = "AUTO_DOOMSCROLL",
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

    private fun resetShortFeedTracking() {
        handler.removeCallbacks(dwellCheckRunnable)
        if (::reelsCounterOverlay.isInitialized) {
            reelsCounterOverlay.hide()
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
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        // Trigger Condition: > 90s continuous Reels/Shorts OR > 8 swipes in 2 minutes
        private const val DOOMSCROLL_TIME_LIMIT_MS = 90_000L
        private const val SWIPE_WINDOW_MS = 120_000L
        private const val DOOMSCROLL_SWIPE_LIMIT = 8
        private const val SWIPE_DEBOUNCE_MS = 1_400L
        private const val SHORT_FEED_EXIT_GRACE_MS = 10_000L
        private const val DWELL_POLL_INTERVAL_MS = 2_000L
        private const val INTERVENTION_DEBOUNCE_MS = 850L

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
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == expected }
        }
    }
}
