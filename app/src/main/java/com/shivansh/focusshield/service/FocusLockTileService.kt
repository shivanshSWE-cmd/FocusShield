package com.shivansh.focusshield.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.shivansh.focusshield.FocusShieldApp
import com.shivansh.focusshield.data.local.FocusSessionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Module D1: Native Samsung One UI Quick Settings Tile toggling "12m Scroll Lock"
 * and showing live remaining MM:SS countdown in the tile subtitle.
 */
class FocusLockTileService : TileService() {

    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        val app = applicationContext as? FocusShieldApp ?: return
        tileScope.launch {
            val prefs = app.container.lockEngine.getSnapshot()
            if (prefs.isLockActive()) {
                // Already locked — surface full lock shield rather than allowing easy tile bypass
                FocusLockForegroundService.showFullOverlay(this@FocusLockTileService)
            } else {
                FocusLockForegroundService.startSession(
                    context = this@FocusLockTileService,
                    mode = FocusSessionEntity.MODE_ANTI_SCROLL_LOCK,
                    durationMinutes = 12,
                    triggerSource = "QUICK_TILE",
                    showOverlayImmediately = false
                )
            }
            refreshTileState()
        }
    }

    private fun refreshTileState() {
        val tile = qsTile ?: return
        val app = applicationContext as? FocusShieldApp ?: return
        tileScope.launch {
            val prefs = app.container.lockEngine.getSnapshot()
            val remaining = prefs.remainingMillis()
            if (remaining > 0L) {
                tile.state = Tile.STATE_ACTIVE
                tile.label = "Focus Lock"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = FocusLockForegroundService.formatMillis(remaining)
                }
            } else {
                tile.state = Tile.STATE_INACTIVE
                tile.label = "12m Scroll Lock"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Ready"
                }
            }
            tile.updateTile()
        }
    }

    override fun onDestroy() {
        tileScope.cancel()
        super.onDestroy()
    }
}
