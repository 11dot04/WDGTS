package com.wdgts.hud

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.Location
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.wdgts.core.Prefs
import com.wdgts.hud.engine.Block
import com.wdgts.hud.engine.HeadingArrow
import com.wdgts.hud.engine.HudRules
import com.wdgts.hud.engine.OutlinePill
import com.wdgts.hud.engine.TapRef
import com.wdgts.hud.engine.Text
import com.wdgts.hud.engine.TogglePill
import com.wdgts.hud.engine.Token
import com.wdgts.widgets.Sched
import java.util.Locale

/**
 * The tools behind the remote widget: a press starts one, its output shows as a line at the top of the HUD for a while,
 * and the remote's tile for it lights up while it is on. Compass, timer, stopwatch, park here, flashlight, do not disturb.
 */
object HudTools {
    const val COMPASS = "compass"
    const val TIMER = "timer"
    const val STOPWATCH = "stopwatch"
    const val PARK = "park"
    const val TORCH = "torch"
    const val DND = "dnd"

    class Tool(val id: String, val label: String, val sub: String, val icon: String)

    val ALL = listOf(
        Tool(COMPASS, "Compass", "A needle to north and the heading, for 20 seconds.", "remote_compass"),
        Tool(TIMER, "Timer", "5, 10 or 25 minutes on repeated taps, then off.", "remote_timer"),
        Tool(STOPWATCH, "Stopwatch", "Start, stop, clear.", "remote_stopwatch"),
        Tool(PARK, "Park here", "Saves the spot; tap again for the way back.", "remote_park"),
        Tool(TORCH, "Flashlight", "A switch for the torch.", "remote_torch"),
        Tool(DND, "Do not disturb", "A switch for the interruption filter.", "remote_dnd"),
    )

    private val main = Handler(Looper.getMainLooper())
    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("hud_tools", Context.MODE_PRIVATE)
    private fun tap(id: String) = TapRef(HudSources.LOCAL, "TOOL:$id")

    // which tiles the remote shows, and which are wide
    fun enabled(c: Context, id: String) = sp(c).getBoolean("on_$id", true)
    fun setEnabled(c: Context, id: String, on: Boolean) = sp(c).edit().putBoolean("on_$id", on).apply()
    fun wide(c: Context, id: String) = sp(c).getBoolean("wide_$id", false)
    fun setWide(c: Context, id: String, on: Boolean) = sp(c).edit().putBoolean("wide_$id", on).apply()

    // ---------------------------------------------------------------- showing things

    @Volatile private var flashTool: String? = null
    @Volatile private var flashUntil = 0L

    fun refresh(c: Context) {
        val app = c.applicationContext
        HudWidget().refreshAll(app)
        HudRemoteWidget().refreshAll(app)
    }

    /** Puts [tool]'s output on the HUD for [ms] and clears it again by itself. */
    private fun flash(c: Context, tool: String, ms: Long) {
        flashTool = tool
        flashUntil = System.currentTimeMillis() + ms
        refresh(c)
        main.postDelayed({ refresh(c) }, ms + 250L)
    }

    /** Redraws every [everyMs] for [totalMs], for the lines that tick (the stopwatch, the way back to the car). */
    private fun pulse(c: Context, totalMs: Long, everyMs: Long) {
        var t = everyMs
        while (t <= totalMs) { main.postDelayed({ refresh(c) }, t); t += everyMs }
    }

    // ---------------------------------------------------------------- pressing

    fun press(c: Context, id: String) {
        val app = c.applicationContext
        com.wdgts.core.Haptics.tick(app)
        when (id) {
            COMPASS -> { if (HudCompass.running()) HudCompass.stop(app) else HudCompass.start(app, 20_000L); flash(app, COMPASS, 20_000L) }
            TIMER -> timerPress(app)
            STOPWATCH -> stopwatchPress(app)
            PARK -> parkPress(app)
            TORCH -> torchToggle(app)
            DND -> dndToggle(app)
        }
    }

    // timer: 5 -> 10 -> 25 -> off
    private val PRESETS = intArrayOf(5, 10, 25)

    private fun timerPress(c: Context) {
        val p = sp(c)
        val end = p.getLong("timer_end", 0L)
        val now = System.currentTimeMillis()
        val next = if (end > now) PRESETS.firstOrNull { it > p.getInt("timer_min", 0) } else PRESETS[0]
        if (next == null) {
            p.edit().remove("timer_end").remove("timer_min").apply()
        } else {
            val e = now + next * 60_000L
            p.edit().putLong("timer_end", e).putInt("timer_min", next).apply()
            Sched.arm(c, HudWidget::class.java, HudWidget.ACTION_TICK, e + 500L, 74)
        }
        refresh(c)
    }

    /** Called when the HUD wakes: finishes a timer that has run out. */
    fun tick(c: Context) {
        val p = sp(c)
        val end = p.getLong("timer_end", 0L)
        val now = System.currentTimeMillis()
        if (end in 1..now) {
            p.edit().remove("timer_end").remove("timer_min").putLong("timer_done", now + 30_000L).apply()
            for (i in 0..2) main.postDelayed({ com.wdgts.core.Haptics.heavy(c) }, i * 350L)
            main.postDelayed({ refresh(c) }, 30_500L)
            refresh(c)
        }
    }

    private fun stopwatchPress(c: Context) {
        val p = sp(c)
        val now = System.currentTimeMillis()
        val start = p.getLong("sw_start", 0L)
        val elapsed = p.getLong("sw_elapsed", 0L)
        when {
            start > 0L -> p.edit().putLong("sw_elapsed", now - start).putLong("sw_start", 0L).apply()      // stop
            elapsed > 0L -> p.edit().putLong("sw_elapsed", 0L).apply()                                      // clear
            else -> p.edit().putLong("sw_start", now).apply()                                              // start
        }
        flash(c, STOPWATCH, 20_000L)
        pulse(c, 20_000L, 1_000L)
    }

    // ---------------------------------------------------------------- park here

    private fun hasLocation(c: Context) =
        c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            c.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun lastKnown(c: Context): Location? {
        if (!hasLocation(c)) return null
        val lm = c.getSystemService(LocationManager::class.java)
        return runCatching {
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
                .mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.time }
        }.getOrNull()
    }

    private fun withLocation(c: Context, done: (Location?) -> Unit) {
        if (!hasLocation(c)) { done(null); return }
        val lm = c.getSystemService(LocationManager::class.java)
        val provider = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .firstOrNull { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        if (provider == null) { done(lastKnown(c)); return }
        try {
            lm.getCurrentLocation(provider, null, c.mainExecutor) { loc -> done(loc ?: lastKnown(c)) }
        } catch (e: SecurityException) {
            done(null)
        }
    }

    fun parked(c: Context) = sp(c).contains("park_lat")
    fun forgetPark(c: Context) { sp(c).edit().remove("park_lat").remove("park_lon").remove("park_at").apply(); refresh(c) }

    private fun parkPress(c: Context) {
        if (parked(c)) { flash(c, PARK, 20_000L); pulse(c, 20_000L, 3_000L); return }
        flash(c, "park_wait", 6_000L)
        withLocation(c) { loc ->
            if (loc == null) { flash(c, "park_need", 6_000L); return@withLocation }
            sp(c).edit().putFloat("park_lat", loc.latitude.toFloat()).putFloat("park_lon", loc.longitude.toFloat()).putLong("park_at", System.currentTimeMillis()).apply()
            flash(c, PARK, 8_000L)
        }
    }

    // ---------------------------------------------------------------- switches

    fun torchOn() = HudSignals.torchOn

    private fun torchToggle(c: Context) {
        val cm = c.getSystemService(CameraManager::class.java)
        val id = runCatching { cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true } }.getOrNull() ?: return
        runCatching { cm.setTorchMode(id, !HudSignals.torchOn) }
        flash(c, TORCH, 3_000L)
    }

    fun dndOn(c: Context): Boolean =
        c.getSystemService(NotificationManager::class.java).currentInterruptionFilter.let { it != NotificationManager.INTERRUPTION_FILTER_ALL && it != NotificationManager.INTERRUPTION_FILTER_UNKNOWN }

    private fun dndToggle(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (!nm.isNotificationPolicyAccessGranted) {
            c.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        val on = dndOn(c)
        runCatching { nm.setInterruptionFilter(if (on) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY) }
        flash(c, DND, 3_000L)
    }

    /** Whether a tool's tile on the remote is lit. */
    fun active(c: Context, id: String): Boolean {
        val now = System.currentTimeMillis()
        val p = sp(c)
        return when (id) {
            COMPASS -> HudCompass.running()
            TIMER -> p.getLong("timer_end", 0L) > now
            STOPWATCH -> p.getLong("sw_start", 0L) > 0L
            PARK -> parked(c)
            TORCH -> torchOn()
            DND -> dndOn(c)
            else -> false
        }
    }

    // ---------------------------------------------------------------- the lines on the HUD

    private val POINTS = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    fun cardinal(deg: Float) = POINTS[(((deg % 360f) + 360f) % 360f / 45f + 0.5f).toInt() % 8]

    fun compassBlock(heading: Float): Block {
        val t = tap(COMPASS)
        val h = ((heading % 360f) + 360f) % 360f
        return Block("tool", listOf(listOf<Token>(HeadingArrow(h, t), Text(cardinal(h), t), OutlinePill("${h.toInt()}°", t))))
    }

    fun timerBlock(minutes: Int): Block {
        val t = tap(TIMER)
        return Block("tool-timer", listOf(listOf<Token>(Text("TIMER", t)) + HudRules.countdownTokens(minutes, t, withHands = true)), pairable = true)
    }

    fun timerDoneBlock(): Block = Block("tool", listOf(listOf<Token>(Text("TIMER DONE", tap(TIMER)))))

    fun stopwatchBlock(elapsedMs: Long, precise: Boolean, running: Boolean): Block {
        val t = tap(STOPWATCH)
        val s = elapsedMs / 1000
        val text = if (precise || !running) "%02d:%02d".format(Locale.US, s / 60, s % 60) else "${(s / 60).coerceAtLeast(1)} MIN"
        return Block(if (precise) "tool" else "tool-sw", listOf(listOf<Token>(Text("STOPWATCH", t), OutlinePill(text, t))), pairable = !precise)
    }

    fun parkBlock(meters: Float, bearing: Float): Block {
        val t = tap(PARK)
        val d = if (meters >= 1000f) "%.1fKM".format(Locale.US, meters / 1000f) else "${(meters / 10f).toInt() * 10}M"
        return Block("tool", listOf(listOf<Token>(Text("CAR", t), OutlinePill(d, t), HeadingArrow(bearing, t), Text(cardinal(bearing), t))))
    }

    fun textBlock(text: String): Block = Block("tool", listOf(listOf<Token>(Text(text, TapRef(HudSources.LOCAL, HudSources.SETTINGS)))))

    fun switchBlock(label: String, on: Boolean, tool: String): Block {
        val t = tap(tool)
        return Block("tool", listOf(listOf<Token>(Text(label, t), TogglePill(on, t))))
    }

    /** What the tools put on the HUD now: the line for the tool just pressed (rank 0) and the ones still running (rank 3). */
    fun blocks(c: Context, now: Long): List<Pair<Int, Block>> {
        val out = ArrayList<Pair<Int, Block>>()
        val p = sp(c)
        val flashing = if (now < flashUntil) flashTool else null
        when (flashing) {
            COMPASS -> out += 0 to compassBlock(HudCompass.heading)
            STOPWATCH -> {
                val start = p.getLong("sw_start", 0L)
                val elapsed = if (start > 0L) now - start else p.getLong("sw_elapsed", 0L)
                out += 0 to stopwatchBlock(elapsed, true, start > 0L)
            }
            PARK -> if (parked(c)) {
                val here = lastKnown(c)
                if (here == null) out += 0 to textBlock("CAR SAVED")
                else {
                    val r = FloatArray(2)
                    Location.distanceBetween(here.latitude, here.longitude, p.getFloat("park_lat", 0f).toDouble(), p.getFloat("park_lon", 0f).toDouble(), r)
                    if (r[0] < 25f) { forgetParkQuiet(c); out += 0 to textBlock("FOUND IT") }
                    else out += 0 to parkBlock(r[0], (r[1] + 360f) % 360f)
                }
            }
            "park_wait" -> out += 0 to textBlock("SAVING SPOT")
            "park_need" -> out += 0 to textBlock("ALLOW LOCATION")
            TORCH -> out += 0 to switchBlock("FLASHLIGHT", torchOn(), TORCH)
            DND -> out += 0 to switchBlock("DO NOT DISTURB", dndOn(c), DND)
        }
        // the ones that keep running
        val end = p.getLong("timer_end", 0L)
        if (end > now) {
            if (flashing != TIMER) out += 3 to timerBlock(((end - now + 59_999L) / 60_000L).toInt())
        } else if (p.getLong("timer_done", 0L) > now) out += 0 to timerDoneBlock()
        val start = p.getLong("sw_start", 0L)
        if (start > 0L && flashing != STOPWATCH) out += 3 to stopwatchBlock(now - start, false, true)
        return out
    }

    private fun forgetParkQuiet(c: Context) { sp(c).edit().remove("park_lat").remove("park_lon").remove("park_at").apply() }
}

/** The compass: the phone's rotation sensor for a short while, turned into a heading from true north. */
object HudCompass {
    @Volatile var heading = 0f
    @Volatile private var until = 0L
    private var sm: SensorManager? = null
    private var lastShown = -999f
    private var lastAt = 0L
    private var declination = 0f
    private var app: Context? = null
    private val main = Handler(Looper.getMainLooper())

    fun running() = System.currentTimeMillis() < until

    private val listener = object : SensorEventListener {
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        override fun onSensorChanged(e: SensorEvent) {
            val r = FloatArray(9)
            SensorManager.getRotationMatrixFromVector(r, e.values)
            val o = FloatArray(3)
            SensorManager.getOrientation(r, o)
            if (Math.abs(Math.toDegrees(o[1].toDouble())) > 55.0) {                 // held upright: read the heading of the back of the phone
                val r2 = FloatArray(9)
                SensorManager.remapCoordinateSystem(r, SensorManager.AXIS_X, SensorManager.AXIS_Z, r2)
                SensorManager.getOrientation(r2, o)
            }
            val h = ((Math.toDegrees(o[0].toDouble()).toFloat() + declination) % 360f + 360f) % 360f
            var d = h - heading
            if (d > 180f) d -= 360f
            if (d < -180f) d += 360f
            heading = ((heading + d * 0.3f) % 360f + 360f) % 360f                      // a little smoothing
            val now = System.currentTimeMillis()
            var step = Math.abs(heading - lastShown)
            if (step > 180f) step = 360f - step
            if (now - lastAt >= 250L && step >= 3f) {
                lastShown = heading
                lastAt = now
                app?.let { HudTools.refresh(it) }
            }
        }
    }

    fun start(c: Context, ms: Long) {
        val a = c.applicationContext
        stop(a)
        app = a
        val s = a.getSystemService(SensorManager::class.java)
        val sensor = s.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) ?: return
        sm = s
        declination = runCatching { GeomagneticField(Prefs.lat(a).toFloat(), Prefs.lon(a).toFloat(), 0f, System.currentTimeMillis()).declination }.getOrDefault(0f)
        until = System.currentTimeMillis() + ms
        s.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        main.postDelayed({ if (!running()) stop(a) }, ms + 100L)
    }

    fun stop(c: Context) {
        sm?.unregisterListener(listener)
        sm = null
        until = 0L
        HudTools.refresh(c)
    }
}
