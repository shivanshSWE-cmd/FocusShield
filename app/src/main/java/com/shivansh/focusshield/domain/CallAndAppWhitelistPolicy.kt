package com.shivansh.focusshield.domain

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.telecom.TelecomManager

/**
 * Enforces:
 * 1. All Phone Call / Dialer / In-Call UI packages are ALWAYS whitelisted during locks.
 * 2. Known scrolling, social, video, and browser apps are strictly blocked from being picked
 *    as the single customizable utility app.
 */
object CallAndAppWhitelistPolicy {

    private val STATIC_CALL_PACKAGES = setOf(
        "com.samsung.android.incallui",
        "com.samsung.android.dialer",
        "com.samsung.android.app.telephonyui",
        "com.android.server.telecom",
        "com.google.android.dialer",
        "com.android.dialer",
        "com.android.incallui",
        "com.android.phone"
    )

    val DEFAULT_MONITORED_SCROLL_PACKAGES = linkedMapOf(
        "com.instagram.android" to "Instagram",
        "com.google.android.youtube" to "YouTube",
        "com.twitter.android" to "X (Twitter)",
        "com.reddit.frontpage" to "Reddit",
        "com.zhiliaoapp.musically" to "TikTok",
        "com.ss.android.ugc.trill" to "TikTok",
        "com.snapchat.android" to "Snapchat",
        "com.facebook.katana" to "Facebook",
        "com.android.chrome" to "Chrome",
        "com.sec.android.app.sbrowser" to "Samsung Internet"
    )

    private val KNOWN_SCROLL_OR_SOCIAL_PACKAGES = setOf(
        "com.instagram.android",
        "com.instagram.lite",
        "com.instagram.barcelona", // Threads
        "com.google.android.youtube",
        "com.google.android.apps.youtube.kids",
        "com.twitter.android",
        "com.reddit.frontpage",
        "com.facebook.katana",
        "com.facebook.lite",
        "com.snapchat.android",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.pinterest",
        "com.linkedin.android",
        "com.quora.android",
        "com.netflix.mediaclient",
        "com.amazon.avod.thirdpartyclient",
        "in.startv.hotstar",
        "tv.twitch.android.app",
        "com.android.chrome",
        "com.sec.android.app.sbrowser",
        "org.mozilla.firefox",
        "com.microsoft.emmx",
        "com.brave.browser",
        "com.opera.browser"
    )

    private val SCROLL_KEYWORDS = listOf(
        "instagram", "youtube", "tiktok", "musically", "reddit", "twitter",
        "snapchat", "facebook", "threads", "pinterest", "browser", "chrome",
        "firefox", "opera", "brave", "netflix", "twitch", "reels", "shorts"
    )

    fun resolveAllowedCallPackages(context: Context): Set<String> {
        val result = STATIC_CALL_PACKAGES.toMutableSet()

        runCatching {
            val telecom = context.getSystemService(TelecomManager::class.java)
            telecom?.defaultDialerPackage?.let { result.add(it) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleMgr = context.getSystemService(RoleManager::class.java)
                @Suppress("DEPRECATION")
                if (roleMgr != null && roleMgr.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                    // TelecomManager covers active default; also query ACTION_DIAL handlers
                }
            }
        }

        runCatching {
            val dialIntent = Intent(Intent.ACTION_DIAL)
            context.packageManager.queryIntentActivities(dialIntent, PackageManager.MATCH_ALL)
                .mapNotNull { it.activityInfo?.packageName }
                .forEach { result.add(it) }
        }

        return result
    }

    fun resolveBrowserPackages(context: Context): Set<String> {
        return runCatching {
            val browserIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER)
            context.packageManager.queryIntentActivities(browserIntent, PackageManager.MATCH_ALL)
                .mapNotNull { it.activityInfo?.packageName }
                .toSet()
        }.getOrDefault(emptySet())
    }

    fun isDisqualifiedFromSingleUtility(
        packageName: String,
        appName: String,
        browserPackages: Set<String>
    ): Boolean {
        val pkgLower = packageName.lowercase()
        val nameLower = appName.lowercase()
        if (packageName in KNOWN_SCROLL_OR_SOCIAL_PACKAGES) return true
        if (packageName in browserPackages) return true
        return SCROLL_KEYWORDS.any { kw -> pkgLower.contains(kw) || nameLower.contains(kw) }
    }
}
