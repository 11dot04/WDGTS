package com.wdgts.hud

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import com.wdgts.core.Awake
import com.wdgts.core.Prefs
import com.wdgts.hud.engine.smartspacer.HudSmartspacerSource
import java.time.LocalDate
import kotlin.concurrent.thread

/**
 * Dynamic receivers (USER_PRESENT, screen on/off and the per-minute TIME_TICK can't be declared in the manifest),
 * so they live for as long as the notification listener does. Feeds [HudSignals] and refreshes the HUD.
 */
class HudHooks(private val c: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private var lastWeather = 0L
    private var attached = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, i: Intent) {
            val now = System.currentTimeMillis()
            // the minute tick is for a screen somebody is looking at; with it off there is nothing to draw
            if (i.action == Intent.ACTION_TIME_TICK && !Awake.interactive(c)) return
            when (i.action) {
                Intent.ACTION_USER_PRESENT -> {
                    val day = LocalDate.now().toEpochDay()
                    if (Prefs.hudUnlockDay(c) != day) Prefs.setHudUnlock(c, day, now)       // first unlock of the day
                    HudRelevance.onUnlock(c)
                }
                Intent.ACTION_POWER_CONNECTED -> {
                    HudSignals.plugAt = System.currentTimeMillis()
                    for (i in 0..6) handler.postDelayed({ refresh() }, i * 120L)       // the frames of the plug going in
                }
                Intent.ACTION_POWER_DISCONNECTED -> refresh()
                android.app.NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> HudRemoteWidget().refreshAll(c)
                Intent.ACTION_SCREEN_ON -> {
                    if (now - HudSignals.lastScreenOff > 20_000L || HudSignals.screenOnSince == 0L) HudSignals.screenOnSince = now
                    HudSmartspacerSource.onScreen(true)
                    Awake.catchUp(c)                       // everything that was skipped while the screen was off, once
                    HudWidget.armFallback(c)
                }
                Intent.ACTION_SCREEN_OFF -> {
                    HudSignals.lastScreenOff = now
                    HudSmartspacerSource.onScreen(false)
                }
                Intent.ACTION_TIME_TICK -> if (now - lastWeather > 30 * 60_000L) {
                    lastWeather = now
                    thread { Weather.refreshIfStale(c); refresh() }
                }
            }
            refresh()
        }
    }

    private val torch = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) { HudSignals.torchOn = enabled; refresh(); HudRemoteWidget().refreshAll(c) }
    }

    private val net = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            HudSignals.onWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            HudSignals.hasCellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
            if (HudSignals.onWifi) HudSignals.lastWifiAt = System.currentTimeMillis()
        }
        override fun onLost(network: Network) { HudSignals.onWifi = false; HudSignals.hasCellular = false }
    }

    private fun refresh() = HudWidget().refreshAll(c)

    fun attach() {
        if (attached) return
        attached = true
        if (HudPrefs.usesSmartspacer(c)) HudSmartspacerSource.start(c) { refresh() }
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT); addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_POWER_CONNECTED); addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(android.app.NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        }
        c.registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED)
        HudBluetooth.attach(c)
        runCatching { c.getSystemService(CameraManager::class.java).registerTorchCallback(torch, handler) }
        runCatching { c.getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(net) }
        if (c.getSystemService(PowerManager::class.java).isInteractive && HudSignals.screenOnSince == 0L) {
            HudSignals.screenOnSince = System.currentTimeMillis()
        }
    }

    fun detach() {
        if (!attached) return
        attached = false
        HudSmartspacerSource.stop()
        runCatching { c.unregisterReceiver(receiver) }
        HudBluetooth.detach(c)
        runCatching { c.getSystemService(CameraManager::class.java).unregisterTorchCallback(torch) }
        runCatching { c.getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(net) }
    }
}
