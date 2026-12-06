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
import android.widget.Toast
import com.shivansh.focusshield.FocusShieldApp
import com.shivansh.focusshield.data.local.AppRuleEntity
import com.shivansh.focusshield.data.local.DistractionLogEntity
import com.shivansh.focusshield.data.local.FocusSessionEntity
import com.shivansh.focusshield.data.local.FocusShieldPreferences
import com.shivansh.focusshield.domain.ScrollingAppClassifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Module A: Multi-Layered Anti-Scroll, Surgical Shorts Blocker & Anti-Bypass Guard.
 *
 * Fixes v1.0 auto-lock threshold failures by:
 * 1. Retaining scroll dwell sessions across realistic 15-second reading/viewing pauses
 *    (instead of resetting after 4.5s).
 * 2. Tracking a 60-second sliding scroll velocity window (>= 18 rapid scroll bursts/min).
 * 3. Accepting TYPE_VIEW_SCROLLED even when ViewPager2/Compose/WebView emits -1 or 0 deltas,
 *    plus throttled TYPE_WINDOW_CONTENT_CHANGED inside target distraction feeds.
 * 4. Ignoring transient IME keyboard & SystemUI shade overlays during scroll tracking.
 */
class ScrollGuardAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var cachedPrefs: FocusShieldPreferences = FocusShieldPreferences()

    @Volatile
    private var cachedRules: Map<String, AppRuleEntity> = emptyMap()

    // Scroll dwell & velocity state
    private var activeScrollPackage: String? = null
    private var scrollSessionStartElapsedMs: Long = 0L
    private var lastScrollActivityElapsedMs: Long = 0L
    private var lastContentEventElapsedMs: Long = 0L
    private val scrollBurstTimestampsMs = ArrayDeque<Long>()

    // Debounce timers
    private var lastInterventionElapsedMs: Long = 0L
    private var lastShortsBackElapsedMs: Long = 0L
    private var lastIntentGateElapsedMs: Long = 0L
    private var lastForegroundPackage: String = ""

    override fun onServiceConnected() {
        super.onServiceConnected()
        val app = applicationContext as? FocusShieldApp ?: return

        serviceScope.launch {
            app.container.lockEngine.preferencesFlow.collect { prefs ->
                cachedPrefs = prefs
            }
        }

        serviceScope.launch {
            app.container.database.appRuleDao().observeAllRules().collect { rules ->
                cachedRules = rules.associateBy { it.packageName }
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

        if (isTransientOverlayOrIme(pkg)) {
            return
        }

        val app = applicationContext as? FocusShieldApp ?: return
        val prefs = cachedPrefs
        val rule = cachedRules[pkg]
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()

        // Never block FocusShield itself
        if (pkg == applicationContext.packageName) {
            resetScrollTracking()
            lastForegroundPackage = pkg
            return
        }

        // Always allow all incoming/outgoing Phone Calls & Dialer screens
        if (ScrollingAppClassifier.isPhoneOrCallPackage(pkg)) {
            if (prefs.isLockActive(nowWall) &&
                safeEvent.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            ) {
                FocusLockForegroundService.collapseToPill(this)
            }
            resetScrollTracking()
            lastForegroundPackage = pkg
            return
        }

        // 1. Active Focus Lock Enforcement (Layer 1)
        if (prefs.isLockActive(nowWall)) {
            val isAllowedCustomApp = rule?.ruleType == AppRuleEntity.RULE_WHITELIST_STUDY_TOOL &&
                !ScrollingAppClassifier.isDisallowedScrollingApp(pkg, rule.appName)

            // Allow only the 1 customizable non-scrolling app and collapse full overlay into draggable pill
            if (isAllowedCustomApp) {
                if (safeEvent.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                    FocusLockForegroundService.collapseToPill(this)
                }
                lastForegroundPackage = pkg
                return
            }

            // Anti-Bypass Settings / Time / Admin Guard
            if (isProtectedSettingsOrAdminScreen(pkg, safeEvent)) {
                performGlobalAction(GLOBAL_ACTION_BACK)
                enforceLockIntervention(nowElapsed, pkg, DistractionLogEntity.TRIGGER_LOCKED_APP_LAUNCH, app)
                return
            }

            if (isHomeLauncher(pkg) || isAllowedSystemDialog(pkg)) {
                lastForegroundPackage = pkg
                return
            }

            // Block every other app during an active lock (except Phone calls, FocusShield, and the 1 custom app)
            enforceLockIntervention(nowElapsed, pkg, DistractionLogEntity.TRIGGER_LOCKED_APP_LAUNCH, app)
            return
        }

        // 2. Unlocked State — Check App Rules
        if (rule == null || rule.ruleType == AppRuleEntity.RULE_ALLOW ||
            rule.ruleType == AppRuleEntity.RULE_WHITELIST_STUDY_TOOL
        ) {
            if (safeEvent.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                resetScrollTracking()
                lastForegroundPackage = pkg
            }
            return
        }

        // 2A. 5-Second Pre-Launch Intent & Breathing Gate (INTENT_GATE_5S)
        if (rule.ruleType == AppRuleEntity.RULE_INTENT_GATE_5S &&
            safeEvent.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            lastForegroundPackage != pkg
        ) {
            lastForegroundPackage = pkg
            if (!prefs.hasValidTempPass(pkg, nowWall) &&
                nowElapsed - lastIntentGateElapsedMs > INTENT_GATE_DEBOUNCE_MS
            ) {
                lastIntentGateElapsedMs = nowElapsed
                FocusLockForegroundService.showIntentGate(
                    context = this,
                    packageName = pkg,
                    appName = rule.appName
                )
                return
            }
        }

        if (safeEvent.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            lastForegroundPackage = pkg
        }

        // 2B. Surgical Short-Form Video Blocker (SHORTS_REELS_ONLY)
        if (rule.ruleType == AppRuleEntity.RULE_SHORTS_REELS_ONLY &&
            (safeEvent.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
                safeEvent.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        ) {
            if (nowElapsed - lastShortsBackElapsedMs > SHORTS_DEBOUNCE_MS &&
                ShortsDetector.isShortFormVideoActive(pkg, rootInActiveWindow)
            ) {
                lastShortsBackElapsedMs = nowElapsed
                performGlobalAction(GLOBAL_ACTION_BACK)
                showToast("Shorts blocked — FocusShield active")

                serviceScope.launch {
                    app.container.lockEngine.recordBlockedAttempt(
                        packageName = pkg,
                        triggerType = DistractionLogEntity.TRIGGER_SHORTS_NODE_DETECTED
                    )
                    val recentCount = app.container.lockEngine.countRecentShortsBlocks(pkg, windowMinutes = 5)
                    if (recentCount >= 3) {
                        resetScrollTracking()
                        performGlobalAction(GLOBAL_ACTION_HOME)
                        FocusLockForegroundService.startSession(
                            context = this@ScrollGuardAccessibilityService,
                            mode = FocusSessionEntity.MODE_ANTI_SCROLL_LOCK,
                            durationMinutes = 12,
                            triggerSource = "SHORTS_ESCALATION",
                            targetAppPackage = pkg,
                            showOverlayImmediately = true
                        )
                    }
                }
                return
            }
        }

        // 2C. Doomscroll Velocity & Continuous Scroll Detector (FULL_BLOCK / SHORTS_REELS_ONLY / INTENT_GATE_5S)
        val isScrollSignal = safeEvent.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED ||
            (safeEvent.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
                nowElapsed - lastContentEventElapsedMs >= CONTENT_SCROLL_SAMPLE_MS &&
                isScrollableSource(safeEvent))

        if (isScrollSignal) {
            if (safeEvent.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
                lastContentEventElapsedMs = nowElapsed
            }
            handleTargetAppScroll(pkg, rule, prefs, nowElapsed)
        }
    }

    private fun isScrollableSource(event: AccessibilityEvent): Boolean {
        if (event.scrollY >= 0 || event.fromIndex >= 0 || event.toIndex >= 0) return true
        val cls = event.className?.toString().orEmpty()
        return cls.contains("RecyclerView", ignoreCase = true) ||
            cls.contains("ViewPager", ignoreCase = true) ||
            cls.contains("ScrollView", ignoreCase = true) ||
            cls.contains("WebView", ignoreCase = true) ||
            cls.contains("ListView", ignoreCase = true)
    }

    private fun handleTargetAppScroll(
        pkg: String,
        rule: AppRuleEntity,
        prefs: FocusShieldPreferences,
        nowElapsed: Long
    ) {
        // Retain continuous dwell across 15s pauses (reading a post or watching a short clip)
        val decayExceeded = (nowElapsed - lastScrollActivityElapsedMs) > SCROLL_DWELL_DECAY_MS
        if (activeScrollPackage != pkg || scrollSessionStartElapsedMs == 0L || decayExceeded) {
            activeScrollPackage = pkg
            scrollSessionStartElapsedMs = nowElapsed
            scrollBurstTimestampsMs.clear()
        }

        // Record distinct scroll bursts (>= 900ms apart) for 60s velocity check (> 18 rapid scrolls/min)
        val lastBurst = scrollBurstTimestampsMs.lastOrNull() ?: 0L
        if (nowElapsed - lastBurst >= SCROLL_BURST_GRANULARITY_MS) {
            scrollBurstTimestampsMs.addLast(nowElapsed)
        }
        while (scrollBurstTimestampsMs.isNotEmpty() &&
            nowElapsed - scrollBurstTimestampsMs.first() > VELOCITY_WINDOW_MS
        ) {
            scrollBurstTimestampsMs.removeFirst()
        }

        lastScrollActivityElapsedMs = nowElapsed

        val dwellDurationMs = nowElapsed - scrollSessionStartElapsedMs
        val effectiveThresholdSec = rule.scrollThresholdSeconds.takeIf { it in 30..120 }
            ?: prefs.globalScrollThresholdSeconds
        val dwellExceeded = dwellDurationMs >= effectiveThresholdSec * 1000L
        val velocityExceeded = scrollBurstTimestampsMs.size >= RAPID_SCROLLS_PER_MIN_THRESHOLD &&
            dwellDurationMs >= 20_000L

        if (dwellExceeded || velocityExceeded) {
            resetScrollTracking()
            lastInterventionElapsedMs = nowElapsed
            performGlobalAction(GLOBAL_ACTION_HOME)
            FocusLockForegroundService.startSession(
                context = this,
                mode = FocusSessionEntity.MODE_ANTI_SCROLL_LOCK,
                durationMinutes = 12,
                triggerSource = "AUTO_DOOMSCROLL",
                targetAppPackage = pkg,
                showOverlayImmediately = true
            )
        }
    }

    private fun enforceLockIntervention(
        nowElapsed: Long,
        pkg: String,
        triggerType: String,
        app: FocusShieldApp
    ) {
        if (nowElapsed - lastInterventionElapsedMs < INTERVENTION_DEBOUNCE_MS) {
            return
        }
        lastInterventionElapsedMs = nowElapsed
        performGlobalAction(GLOBAL_ACTION_HOME)
        FocusLockForegroundService.showFullOverlay(this)
        serviceScope.launch {
            app.container.lockEngine.recordBlockedAttempt(pkg, triggerType)
        }
    }

    private fun isProtectedSettingsOrAdminScreen(pkg: String, event: AccessibilityEvent): Boolean {
        if (pkg == SAMSUNG_ACCESSIBILITY_PACKAGE) return true
        if (pkg !in PROTECTED_SETTINGS_PACKAGES) return false

        val cls = event.className?.toString().orEmpty()
        if (cls.contains("Accessibility", ignoreCase = true) ||
            cls.contains("InstalledAppDetails", ignoreCase = true) ||
            cls.contains("DeviceAdmin", ignoreCase = true) ||
            cls.contains("DateTimeSettings", ignoreCase = true)
        ) {
            val root = rootInActiveWindow ?: return true
            return containsAnyKeyword(root, PROTECTED_KEYWORDS)
        }

        val root = rootInActiveWindow ?: return false
        return containsAnyKeyword(root, STRICT_TAMPER_KEYWORDS)
    }

    private fun containsAnyKeyword(root: AccessibilityNodeInfo, keywords: List<String>): Boolean {
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.add(root to 0)
        var inspected = 0

        while (queue.isNotEmpty() && inspected < MAX_INSPECTED_NODES) {
            val (node, depth) = queue.removeFirst()
            inspected++

            val text = node.text?.toString().orEmpty()
            val desc = node.contentDescription?.toString().orEmpty()
            for (keyword in keywords) {
                if (text.contains(keyword, ignoreCase = true) ||
                    desc.contains(keyword, ignoreCase = true)
                ) {
                    return true
                }
            }

            if (depth < MAX_TREE_DEPTH) {
                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { queue.add(it to (depth + 1)) }
                }
            }
        }
        return false
    }

    private fun showToast(message: String) {
        mainHandler.post {
            Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun isTransientOverlayOrIme(pkg: String): Boolean =
        pkg == "com.android.systemui" ||
            pkg.contains("inputmethod", ignoreCase = true) ||
            pkg.contains("honeyboard", ignoreCase = true) ||
            pkg.contains("gboard", ignoreCase = true) ||
            pkg == "com.samsung.android.app.cocktailbarservice"

    private fun isHomeLauncher(pkg: String): Boolean =
        pkg.contains("launcher", ignoreCase = true) ||
            pkg == "com.sec.android.app.launcher"

    private fun isAllowedSystemDialog(pkg: String): Boolean =
        pkg == "com.android.settings" ||
            pkg == "com.android.permissioncontroller" ||
            pkg == "com.google.android.permissioncontroller" ||
            pkg.contains("biometrics", ignoreCase = true) ||
            pkg == "com.samsung.android.app.aodservice"

    private fun resetScrollTracking() {
        activeScrollPackage = null
        scrollSessionStartElapsedMs = 0L
        lastScrollActivityElapsedMs = 0L
        scrollBurstTimestampsMs.clear()
    }

    override fun onInterrupt() {
        resetScrollTracking()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val SCROLL_DWELL_DECAY_MS = 15_000L
        private const val VELOCITY_WINDOW_MS = 60_000L
        private const val SCROLL_BURST_GRANULARITY_MS = 900L
        private const val CONTENT_SCROLL_SAMPLE_MS = 450L
        private const val RAPID_SCROLLS_PER_MIN_THRESHOLD = 18

        private const val INTERVENTION_DEBOUNCE_MS = 900L
        private const val SHORTS_DEBOUNCE_MS = 1_200L
        private const val INTENT_GATE_DEBOUNCE_MS = 2_000L
        private const val MAX_INSPECTED_NODES = 90
        private const val MAX_TREE_DEPTH = 10

        private const val SAMSUNG_ACCESSIBILITY_PACKAGE = "com.samsung.accessibility"
        private val PROTECTED_SETTINGS_PACKAGES = setOf(
            "com.android.settings",
            "com.google.android.packageinstaller",
            "com.samsung.android.packageinstaller"
        )

        private val STRICT_TAMPER_KEYWORDS = listOf(
            "FocusShield",
            "FocusShield Scroll Guard",
            "Date and time",
            "Automatic date and time",
            "Device admin"
        )

        private val PROTECTED_KEYWORDS = listOf(
            "FocusShield",
            "Accessibility",
            "Force stop",
            "Uninstall",
            "Device admin",
            "Date and time",
            "Set time",
            "Installed apps",
            "Installed services"
        )

        fun isServiceEnabled(context: Context): Boolean {
            val expectedComponent = ComponentName(
                context,
                ScrollGuardAccessibilityService::class.java
            )
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false

            return enabledServices.split(':').any { entry ->
                ComponentName.unflattenFromString(entry) == expectedComponent
            }
        }
    }
}
