package com.wdgts.hud

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * The HUD remote's buttons as Quick Settings tiles: every tool is also a tile you can add to the panel, with the same
 * result on the HUD and the same lit state as on the remote widget.
 */
abstract class HudToolTile : TileService() {
    protected abstract val tool: String

    override fun onStartListening() = sync()

    override fun onClick() {
        if (tool == HudTools.DND && !getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
            else @Suppress("DEPRECATION") startActivityAndCollapse(intent)
            return
        }
        HudTools.press(this, tool)
        sync()
    }

    private fun sync() {
        val t = qsTile ?: return
        t.label = HudTools.ALL.firstOrNull { it.id == tool }?.label ?: tool
        t.state = if (HudTools.active(this, tool)) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.updateTile()
    }
}

class ToolTileCompass : HudToolTile() { override val tool = HudTools.COMPASS }
class ToolTileTimer : HudToolTile() { override val tool = HudTools.TIMER }
class ToolTileStopwatch : HudToolTile() { override val tool = HudTools.STOPWATCH }
class ToolTilePark : HudToolTile() { override val tool = HudTools.PARK }
class ToolTileTorch : HudToolTile() { override val tool = HudTools.TORCH }
class ToolTileDnd : HudToolTile() { override val tool = HudTools.DND }
class ToolTilePomodoro : HudToolTile() { override val tool = HudTools.POMO }
class ToolTileLevel : HudToolTile() { override val tool = HudTools.LEVEL }
class ToolTileBaro : HudToolTile() { override val tool = HudTools.BARO }
class ToolTileLight : HudToolTile() { override val tool = HudTools.LIGHT }
class ToolTileSpeed : HudToolTile() { override val tool = HudTools.SPEED }
class ToolTileRinger : HudToolTile() { override val tool = HudTools.RINGER }
class ToolTileCoin : HudToolTile() { override val tool = HudTools.COIN }
class ToolTileDice : HudToolTile() { override val tool = HudTools.DICE }

object HudToolTiles {
    private val ALL = listOf<Class<out TileService>>(
        ToolTileCompass::class.java,
        ToolTileTimer::class.java,
        ToolTileStopwatch::class.java,
        ToolTilePark::class.java,
        ToolTileTorch::class.java,
        ToolTileDnd::class.java,
        ToolTilePomodoro::class.java,
        ToolTileLevel::class.java,
        ToolTileBaro::class.java,
        ToolTileLight::class.java,
        ToolTileSpeed::class.java,
        ToolTileRinger::class.java,
        ToolTileCoin::class.java,
        ToolTileDice::class.java,
    )

    /** Asks every added tile to refresh its state. */
    fun syncAll(c: Context) {
        for (k in ALL) runCatching { TileService.requestListeningState(c, ComponentName(c, k)) }
    }
}
