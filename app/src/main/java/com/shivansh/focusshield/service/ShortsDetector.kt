package com.shivansh.focusshield.service

import android.view.accessibility.AccessibilityNodeInfo

/**
 * Traverses active window AccessibilityNodeInfo with bounded BFS to detect
 * YouTube Shorts and Instagram Reels player/tab nodes without full-app blocking.
 */
object ShortsDetector {

    private const val MAX_NODES = 110
    private const val MAX_DEPTH = 14

    private val YOUTUBE_SHORTS_VIEW_IDS = listOf(
        "reel_recycler",
        "shorts_player",
        "reel_watch_fragment_root",
        "reel_player_page_container",
        "shorts_pivot"
    )

    private val INSTAGRAM_REELS_VIEW_IDS = listOf(
        "clips_viewer",
        "reel_viewer",
        "clips_video_container",
        "clips_tab"
    )

    fun isShortFormVideoActive(packageName: String, root: AccessibilityNodeInfo?): Boolean {
        if (root == null) return false
        val isYouTube = packageName.contains("youtube", ignoreCase = true)
        val isInstagram = packageName.contains("instagram", ignoreCase = true)
        if (!isYouTube && !isInstagram) return false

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
                if (YOUTUBE_SHORTS_VIEW_IDS.any { viewId.contains(it) }) {
                    return true
                }
                if (node.isSelected &&
                    (desc.equals("Shorts", ignoreCase = true) || text.equals("Shorts", ignoreCase = true))
                ) {
                    return true
                }
            }

            if (isInstagram) {
                if (INSTAGRAM_REELS_VIEW_IDS.any { viewId.contains(it) }) {
                    return true
                }
                if (node.isSelected &&
                    (desc.equals("Reels", ignoreCase = true) || text.equals("Reels", ignoreCase = true))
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
