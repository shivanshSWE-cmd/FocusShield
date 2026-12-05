package com.focusshield.app.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.focusshield.app.FocusShieldApp
import com.focusshield.app.data.local.FocusLockPreferences
import com.focusshield.app.data.local.LockLogEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Layer 1 Enforcement & Doomscroll Guard:
 * 1. Tracks continuous vertical scroll sessions in blacklisted apps; triggers the 12-minute lock
 *    when sustained scrolling exceeds the configured threshold (default 45s).
 * 2. During an active lock, intercepts blacklisted app launches/scrolls AND blocks access to
 *    FocusShield's App Info & Accessibility Settings screens to prevent mid-lock tampering.
 */
class ScrollGuardAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var cachedPrefs: FocusLockPreferences = FocusLockPreferences()

    private var activeScrollPackage: String? = null
    private var scrollSessionStartElapsedMs: Long = 0L
    private var lastScrollEventElapsedMs: Long = 0L
    private var lastInterventionElapsedMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        val app = applicationContext as? FocusShieldApp ?: return
        serviceScope.launch {
            app.container.focusLockRepository.preferencesFlow.collect { prefs ->
                cachedPrefs = prefs
            }
        }
        serviceScope.launch(Dispatchers.IO) {
            val snapshot = app.container.focusLockRepository.getSnapshot()
            if (snapshot.isLockActive()) {
                FocusLockForegroundService.resumeIfActive(this@ScrollGuardAccessibilityService)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val safeEvent = event ?: return
        val pkg = safeEvent.packageName?.toString() ?: return
        if (pkg == applicationContext.packageName) {
            resetScrollTracking()
            return
        }

        val prefs = cachedPrefs
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()

        // 1. Active Lock Enforcement (Layer 1)
        if (prefs.isLockActive(nowWall)) {
            if (pkg in prefs.targetPackages) {
                enforceLockIntervention(nowElapsed)
                return
            }

            if (isProtectedSettingsTarget(pkg, safeEvent)) {
                enforceLockIntervention(nowElapsed)
                return
            }
            return
        }

        // 2. Doomscroll Guard (Auto-Scroll Intervention when unlocked)
        if (pkg !in prefs.targetPackages) {
            if (safeEvent.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                !isTransientSystemUi(pkg)
            ) {
                resetScrollTracking()
            }
            return
        }

        if (safeEvent.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            handleTargetAppScroll(pkg, safeEvent, prefs, nowElapsed)
        }
    }

    private fun handleTargetAppScroll(
        pkg: String,
        event: AccessibilityEvent,
        prefs: FocusLockPreferences,
        nowElapsed: Long
    ) {
        // Ignore zero-movement synthetic scroll events when delta metrics are reported.
        val hasScrollMetadata = event.scrollY >= 0 || event.fromIndex >= 0 || event.itemCount > 0
        if (!hasScrollMetadata && event.scrollDeltaY == 0) return

        val gapExceeded = (nowElapsed - lastScrollEventElapsedMs) > SCROLL_INACTIVITY_GAP_MS
        if (activeScrollPackage != pkg || scrollSessionStartElapsedMs == 0L || gapExceeded) {
            activeScrollPackage = pkg
            scrollSessionStartElapsedMs = nowElapsed
        }
        lastScrollEventElapsedMs = nowElapsed

        val continuousScrollDurationMs = nowElapsed - scrollSessionStartElapsedMs
        val thresholdMs = prefs.scrollThresholdSeconds * 1000L
        if (continuousScrollDurationMs >= thresholdMs) {
            resetScrollTracking()
            lastInterventionElapsedMs = nowElapsed
            performGlobalAction(GLOBAL_ACTION_HOME)
            FocusLockForegroundService.startLock(
                context = this,
                triggerSource = LockLogEntity.SOURCE_AUTO_DOOMSCROLL,
                targetAppPackage = pkg,
                showOverlayImmediately = true
            )
        }
    }

    private fun enforceLockIntervention(nowElapsed: Long) {
        if (nowElapsed - lastInterventionElapsedMs < INTERVENTION_DEBOUNCE_MS) {
            return
        }
        lastInterventionElapsedMs = nowElapsed
        performGlobalAction(GLOBAL_ACTION_HOME)
        FocusLockForegroundService.showOverlay(this)
    }

    /**
     * One UI 9.0 / Android 17 Anti-Bypass Guard:
     * Prevents opening FocusShield's App Info (Force Stop / Uninstall) or Accessibility Settings
     * while a 12-minute focus lock countdown is active.
     */
    private fun isProtectedSettingsTarget(pkg: String, event: AccessibilityEvent): Boolean {
        if (pkg == SAMSUNG_ACCESSIBILITY_PACKAGE) return true
        if (pkg !in PROTECTED_SETTINGS_PACKAGES) return false

        val className = event.className?.toString().orEmpty()
        if (className.contains("Accessibility", ignoreCase = true) ||
            className.contains("InstalledAppDetails", ignoreCase = true) ||
            className.contains("ManageOverlay", ignoreCase = true)
        ) {
            // Confirm FocusShield or Accessibility controls are actually on screen before blocking.
            val root = rootInActiveWindow ?: return true
            return containsAnyKeyword(root, PROTECTED_SCREEN_KEYWORDS)
        }

        val root = rootInActiveWindow ?: return false
        return containsAnyKeyword(root, APP_TAMPER_KEYWORDS)
    }

    private fun containsAnyKeyword(
        root: AccessibilityNodeInfo,
        keywords: List<String>
    ): Boolean {
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.add(root to 0)
        var inspectedNodes = 0

        while (queue.isNotEmpty() && inspectedNodes < MAX_INSPECTED_NODES) {
            val (node, depth) = queue.removeFirst()
            inspectedNodes++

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
                    node.getChild(i)?.let { child ->
                        queue.add(child to (depth + 1))
                    }
                }
            }
        }
        return false
    }

    private fun isTransientSystemUi(pkg: String): Boolean =
        pkg == "com.android.systemui" || pkg == "com.samsung.android.app.cocktailbarservice"

    private fun resetScrollTracking() {
        activeScrollPackage = null
        scrollSessionStartElapsedMs = 0L
        lastScrollEventElapsedMs = 0L
    }

    override fun onInterrupt() {
        resetScrollTracking()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val SCROLL_INACTIVITY_GAP_MS = 4_500L
        private const val INTERVENTION_DEBOUNCE_MS = 900L
        private const val MAX_INSPECTED_NODES = 80
        private const val MAX_TREE_DEPTH = 10

        private const val SAMSUNG_ACCESSIBILITY_PACKAGE = "com.samsung.accessibility"
        private val PROTECTED_SETTINGS_PACKAGES = setOf(
            "com.android.settings",
            "com.google.android.packageinstaller",
            "com.samsung.android.packageinstaller"
        )

        private val APP_TAMPER_KEYWORDS = listOf(
            "FocusShield",
            "FocusShield Scroll Guard",
            "Installed apps",
            "Installed services",
            "Downloaded apps"
        )

        private val PROTECTED_SCREEN_KEYWORDS = listOf(
            "FocusShield",
            "Accessibility",
            "Force stop",
            "Uninstall",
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
