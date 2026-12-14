package com.shivansh.focusshield.service

import android.view.accessibility.AccessibilityNodeInfo

/**
 * Inspects rootInActiveWindow with bounded BFS to verify whether the user is
 * actively inside a short-form vertical feed (Instagram Reels, YouTube Shorts,
 * TikTok, Snapchat Spotlight), leaving normal long-form YouTube videos,
 * YouTube Search, and Instagram DMs uninterrupted.
 */
object ShortsDetector {

    private const val MAX_NODES = 120
    private const val MAX_DEPTH = 15

    private val YOUTUBE_SHORTS_IDS = listOf(
        "reel_recycler",
        "shorts_player",
        "reel_watch_fragment_root",
        "reel_player_page_container"
    )

    private val YOUTUBE_LONGFORM_SAFE_IDS = listOf(
        "watch_player",
        "player_fragment_container",
        "search_edit_text"
    )

    private val INSTAGRAM_REELS_IDS = listOf(
        "clips_viewer",
        "reel_viewer",
        "clips_video_container",
        "clips_ufi"
    )

    private val INSTAGRAM_SAFE_IDS = listOf(
        "direct_inbox",
        "direct_thread",
        "thread_fragment"
    )

    private val SNAPCHAT_SPOTLIGHT_IDS = listOf(
        "spotlight",
        "opera_view",
        "story_player_view"
    )

    private val SNAPCHAT_CHAT_SAFE_IDS = listOf(
        "chat_message",
        "chat_input",
        "feed_list"
    )

    fun isShortFormFeedActive(packageName: String, root: AccessibilityNodeInfo?): Boolean {
        if (root == null) return false
        val isYouTube = packageName.contains("youtube", ignoreCase = true)
        val isInstagram = packageName.contains("instagram", ignoreCase = true)
        val isTikTok = packageName.contains("musically", ignoreCase = true) ||
            packageName.contains("trill", ignoreCase = true) ||
            packageName.contains("tiktok", ignoreCase = true)
        val isSnapchat = packageName.contains("snapchat", ignoreCase = true)

        if (isTikTok) return true
        if (!isYouTube && !isInstagram && !isSnapchat) return false

        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.add(root to 0)
        var visited = 0

        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val (node, depth) = queue.removeFirst()
            visited++

            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            val desc = node.contentDescription?.toString().orEmpty()
            val text = node.text?.toString().orEmpty()

            if (isYouTube) {
                if (YOUTUBE_LONGFORM_SAFE_IDS.any { viewId.contains(it) }) {
                    return false
                }
                if (YOUTUBE_SHORTS_IDS.any { viewId.contains(it) }) {
                    return true
                }
                if (node.isSelected &&
                    (desc.equals("Shorts", ignoreCase = true) || text.equals("Shorts", ignoreCase = true))
                ) {
                    return true
                }
            }

            if (isInstagram) {
                if (INSTAGRAM_SAFE_IDS.any { viewId.contains(it) }) {
                    return false
                }
                if (INSTAGRAM_REELS_IDS.any { viewId.contains(it) }) {
                    return true
                }
                if (node.isSelected &&
                    (desc.equals("Reels", ignoreCase = true) || text.equals("Reels", ignoreCase = true))
                ) {
                    return true
                }
            }

            if (isSnapchat) {
                if (SNAPCHAT_CHAT_SAFE_IDS.any { viewId.contains(it) }) {
                    return false
                }
                if (SNAPCHAT_SPOTLIGHT_IDS.any { viewId.contains(it) } ||
                    (node.isSelected && (desc.contains("Spotlight", true) || text.contains("Spotlight", true)))
                ) {
                    return true
                }
            }

            if (depth < MAX_DEPTH) {
                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { child ->
                        queue.add(child to (depth + 1))
                    }
                }
            }
        }
        return false
    }
}
