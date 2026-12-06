package com.shivansh.focusshield.domain

/**
 * Classifies phone/dialer packages (always permitted during locks) and
 * infinite-scroll/browser packages (prohibited from the 1 customizable allowed app slot).
 */
object ScrollingAppClassifier {

    private val PHONE_CALL_EXACT_PACKAGES = setOf(
        "com.samsung.android.incallui",
        "com.samsung.android.dialer",
        "com.samsung.android.server.telecom",
        "com.samsung.android.app.telephonyui",
        "com.android.incallui",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.server.telecom",
        "com.android.phone"
    )

    private val SCROLLING_PACKAGES = setOf(
        "com.instagram.android",
        "com.instagram.lite",
        "com.instagram.barcelona",
        "com.google.android.youtube",
        "com.google.android.apps.youtube.kids",
        "com.twitter.android",
        "com.x.android",
        "com.reddit.frontpage",
        "com.laurencedawson.reddit_sync",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.facebook.katana",
        "com.facebook.lite",
        "com.snapchat.android",
        "com.pinterest",
        "com.linkedin.android",
        "com.tumblr",
        "com.quora.android",
        "in.mohalla.sharechat",
        "in.mohalla.video",
        "com.eterno.shortvideos",
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.sec.android.app.sbrowser",
        "com.sec.android.app.sbrowser.beta",
        "org.mozilla.firefox",
        "org.mozilla.fenix",
        "com.microsoft.emmx",
        "com.brave.browser",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.duckduckgo.mobile.android",
        "com.google.android.googlequicksearchbox",
        "com.samsung.android.app.spage",
        "flipboard.app",
        "com.nis.app"
    )

    private val SCROLLING_KEYWORDS = listOf(
        "instagram",
        "youtube",
        "tiktok",
        "musically",
        "reddit",
        "snapchat",
        "pinterest",
        "facebook",
        "threads",
        "twitter",
        "shorts",
        "reels",
        "browser",
        "chrome",
        "firefox",
        "sbrowser"
    )

    fun isPhoneOrCallPackage(packageName: String): Boolean {
        val lower = packageName.lowercase()
        if (lower in PHONE_CALL_EXACT_PACKAGES) return true
        return lower.endsWith(".incallui") ||
            lower.endsWith(".dialer") ||
            lower.contains("telephonyui") ||
            lower.contains("server.telecom")
    }

    fun isDisallowedScrollingApp(packageName: String, appName: String = ""): Boolean {
        val pkgLower = packageName.lowercase()
        val nameLower = appName.lowercase()
        if (pkgLower in SCROLLING_PACKAGES) return true
        return SCROLLING_KEYWORDS.any { kw ->
            pkgLower.contains(kw) || nameLower.contains(kw)
        }
    }
}
