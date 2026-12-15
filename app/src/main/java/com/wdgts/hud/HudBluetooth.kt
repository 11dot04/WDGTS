package com.wdgts.hud

import android.Manifest
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import com.wdgts.hud.engine.BatteryRing
import com.wdgts.hud.engine.Block
import com.wdgts.hud.engine.GlyphToken
import com.wdgts.hud.engine.HudGlyph
import com.wdgts.hud.engine.TapRef
import com.wdgts.hud.engine.Text
import com.wdgts.hud.engine.Token
import java.util.concurrent.ConcurrentHashMap

/**
 * The battery of connected earbuds, as a complication: [earbuds glyph] (78) NAME. The level comes from the system's own
 * battery-level broadcast for a Bluetooth device (the same one microtag listens to), so it needs the Nearby devices
 * permission (BLUETOOTH_CONNECT) and nothing else. The broadcast fires when the device connects and when its level
 * changes, so a device that connected before the receiver was registered shows up with its next report.
 *
 * Only earbuds and headphones for now (see [isBuds]). Class 1 while they have just connected or the level is 20 % or
 * lower; otherwise ambient: it steps aside after a few unlocks and returns each time the level drops by ten.
 */
object HudBluetooth {
    const val FLAG = "bt_on"
    private const val ACTION_BATTERY = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
    private const val EXTRA_BATTERY = "android.bluetooth.device.extra.BATTERY_LEVEL"
    private const val FRESH_MS = 5 * 60_000L
    private const val LOW = 20

    private class Bud(var name: String, var level: Int, var connectedAt: Long)

    private val buds = ConcurrentHashMap<String, Bud>()
    @Volatile private var receiver: BroadcastReceiver? = null

    fun granted(c: Context) = c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    /** Starts listening; cheap to call again. Lives as long as the notification listener, like the other HUD receivers. */
    @Synchronized
    fun attach(c: Context) {
        if (receiver != null) return
        val app = c.applicationContext
        val r = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, i: Intent) = handle(app, i)
        }
        val f = IntentFilter().apply {
            addAction(ACTION_BATTERY)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        app.registerReceiver(r, f, Context.RECEIVER_EXPORTED)
        receiver = r
    }

    @Synchronized
    fun detach(c: Context) {
        receiver?.let { runCatching { c.applicationContext.unregisterReceiver(it) } }
        receiver = null
    }

    private fun handle(c: Context, i: Intent) {
        if (!granted(c)) return
        val d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java) ?: return
        if (!isBuds(d)) return
        val key = runCatching { d.address }.getOrNull() ?: return
        val now = System.currentTimeMillis()
        when (i.action) {
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> buds.remove(key)
            BluetoothDevice.ACTION_ACL_CONNECTED -> buds.getOrPut(key) { Bud(nameOf(d), -1, now) }.also { it.connectedAt = now }
            ACTION_BATTERY -> {
                val level = i.getIntExtra(EXTRA_BATTERY, -1)
                if (level in 0..100) buds.getOrPut(key) { Bud(nameOf(d), level, now) }.also { it.level = level }
            }
        }
        HudWidget().refreshAll(c)
    }

    /** Earbuds and headphones: the audio headset classes. A device that does not say what it is is let through. */
    private fun isBuds(d: BluetoothDevice): Boolean {
        val cls = runCatching { d.bluetoothClass }.getOrNull() ?: return true
        if (cls.majorDeviceClass != BluetoothClass.Device.Major.AUDIO_VIDEO) return false
        return cls.deviceClass == BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET ||
            cls.deviceClass == BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES ||
            cls.deviceClass == BluetoothClass.Device.AUDIO_VIDEO_HANDSFREE
    }

    private fun nameOf(d: BluetoothDevice): String = runCatching { d.name }.getOrNull().orEmpty().uppercase().take(14)

    /** The connected pair with the lowest level (one complication, one device, for now). */
    fun block(c: Context, now: Long): Pair<Int, Block>? {
        if (!HudNativePrefs.flag(c, FLAG, true) || !granted(c)) return null
        val b = buds.values.filter { it.level >= 0 }.minByOrNull { it.level } ?: return null
        val urgent = b.level <= LOW || now - b.connectedAt < FRESH_MS
        if (!urgent && !HudRelevance.allow(c, "buds", "${b.level / 10}")) return null
        return (if (urgent) 1 else 3) to blockFor(b.name, b.level)
    }

    /** [earbuds] (78) NAME; the name goes first when the line is short of room. */
    fun blockFor(name: String, level: Int): Block {
        val t = TapRef(HudSources.LOCAL, HudSources.SETTINGS)
        val head = listOf<Token>(GlyphToken(HudGlyph.EARBUDS, t), BatteryRing(level, t))
        val named = if (name.isBlank()) head else head + Text(name, t)
        return Block("buds", listOf(head), folds = listOf(named, head), pairable = true)
    }
}
