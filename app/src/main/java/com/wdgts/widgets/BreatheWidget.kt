package com.wdgts.widgets

import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import androidx.compose.remote.creation.compose.action.PendingIntentAction
import androidx.compose.remote.creation.compose.action.RemoteAction
import androidx.compose.remote.creation.compose.capture.captureSingleRemoteDocument
import androidx.compose.remote.creation.compose.layout.RemoteAlignment
import androidx.compose.remote.creation.compose.layout.RemoteBox
import androidx.compose.remote.creation.compose.layout.RemoteCanvas
import androidx.compose.remote.creation.compose.layout.RemoteComposable
import androidx.compose.remote.creation.compose.layout.RemoteOffset
import androidx.compose.remote.creation.compose.layout.RemoteSize
import androidx.compose.remote.creation.compose.modifier.RemoteModifier
import androidx.compose.remote.creation.compose.modifier.clickable
import androidx.compose.remote.creation.compose.modifier.fillMaxSize
import androidx.compose.remote.creation.compose.state.RemoteFloat
import androidx.compose.remote.creation.compose.state.RemotePaint
import androidx.compose.remote.creation.compose.state.RemotePaintingStyle
import androidx.compose.remote.creation.compose.state.RemoteString
import androidx.compose.remote.creation.compose.state.RemoteTimeVariables
import androidx.compose.remote.creation.compose.state.rc
import androidx.compose.remote.creation.compose.state.rf
import androidx.compose.remote.creation.compose.state.rs
import androidx.compose.remote.creation.profile.RcPlatformProfiles
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.wdgts.R
import com.wdgts.core.Prefs
import com.wdgts.core.Render
import java.util.Calendar
import kotlinx.coroutines.runBlocking

/**
 * A breathing pattern: seconds breathing in, holding full, breathing out, holding empty.
 *
 * The whole cycle must divide an hour exactly (3600 s). The launcher's clock variable wraps every hour, and a cycle
 * that divides it makes that wrap land on the start of a breath instead of cutting one in half.
 */
/** The three drawings, after Nothing's Breathing break widgets: Calm (rays), Focus (meridians), Relax (circle and lenses). */
enum class BreatheArt(val label: String, val accent: Color) {
    CALM("CALM", Color(0xFFB9B7FF)),      // lavender
    FOCUS("FOCUS", Color(0xFFFFC29A)),    // warm peach
    RELAX("RELAX", Color(0xFF8FE3B8)),    // soft green
}

class BreathePattern(
    val name: String,
    val inhale: Int,
    val holdIn: Int,
    val exhale: Int,
    val holdOut: Int,
    val blurb: String,
    val art: BreatheArt,
) {
    val total: Int get() = inhale + holdIn + exhale + holdOut

    /** A tap runs about a minute of breathing: whole cycles, so it always ends on an empty breath. */
    val cycles: Int get() = maxOf(2, Math.round(60f / total))

    /** Breaths a minute at this pace. */
    val perMinute: Float get() = 60f / total

    /** "4·4·4·4": the four numbers as a person says them. */
    val spoken: String get() = "$inhale·$holdIn·$exhale·$holdOut"
}

val BREATHE_PATTERNS = listOf(
    BreathePattern("Box", 4, 4, 4, 4, "Four in, four held, four out, four held. Steady and even; good before something stressful.", BreatheArt.FOCUS),
    BreathePattern("Calm", 5, 0, 5, 0, "Five in, five out: about six breaths a minute, the pace that tends to settle heart rate.", BreatheArt.CALM),
    BreathePattern("Long out", 4, 0, 8, 0, "A short breath in and a long one out. The slow exhale is what quietens you down.", BreatheArt.RELAX),
    BreathePattern("4-7-8", 4, 7, 8, 1, "Four in, seven held, eight out, with a one second rest so the cycle lasts twenty.", BreatheArt.RELAX),
)

/**
 * The breathing widget. It is not a bitmap: it sends the launcher a small drawn document (Remote Compose, which
 * Android 15 and up carries inside a RemoteViews) in which the circle's size, the word and the countdown are formulas
 * of the clock. The launcher evaluates them every frame by itself, so the app sleeps and nothing is re-pushed.
 *
 * At rest it is a still drawing. A tap starts about a minute of guided breathing (the drawing swells and shrinks, the
 * word and the seconds left show), then it settles back. The tap is handled inside the document: it stores the
 * document's own animation clock, and every frame is a formula of the time since that tap. Choosing a different
 * pattern in the app rebuilds the document with that pattern's numbers.
 */
class BreatheWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = build(context)
        for (id in appWidgetIds) appWidgetManager.updateAppWidget(id, views)
    }

    /**
     * A launcher plays a drawn widget but only dispatches PendingIntent clicks from it, so a tap comes here as a broadcast:
     * the start time is stored, the document is rebuilt with that moment baked in, and an alarm rebuilds it once more at the
     * end of the session so it goes back to rest (and cannot replay tomorrow at the same minute).
     */
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TAP -> {
                val now = System.currentTimeMillis()
                Prefs.setBreatheStart(context, now)
                refreshAll(context)
                Sched.arm(context, BreatheWidget::class.java, ACTION_END, now + sessionMs(context) + 1500L, 71)
            }
            ACTION_END -> {
                if (System.currentTimeMillis() >= Prefs.breatheStart(context) + sessionMs(context)) Prefs.setBreatheStart(context, 0L)
                refreshAll(context)
            }
            // A widget keeps showing the last thing it was given (even an error message) until something rebuilds it,
            // and this widget has no update period. So rebuild it whenever the app itself has just been updated.
            Intent.ACTION_MY_PACKAGE_REPLACED -> refreshAll(context)
            else -> super.onReceive(context, intent)
        }
    }

    companion object {
        const val ACTION_TAP = "com.wdgts.BREATHE_TAP"
        const val ACTION_END = "com.wdgts.BREATHE_END"

        fun pattern(c: Context): BreathePattern = BREATHE_PATTERNS[Prefs.breathePattern(c).coerceIn(0, BREATHE_PATTERNS.lastIndex)]

        private fun sessionMs(c: Context): Long = pattern(c).let { it.cycles * it.total * 1000L }

        /** Rebuild every placed Breathe widget, after the pattern changed or a session started or ended. */
        fun refreshAll(c: Context) {
            val m = AppWidgetManager.getInstance(c)
            val ids = m.getAppWidgetIds(ComponentName(c, BreatheWidget::class.java))
            if (ids.isEmpty()) return
            val views = build(c)
            for (id in ids) m.updateAppWidget(id, views)
        }

        /**
         * Seconds into the current hour at [ms], as the document's own clock reads it (its clock counts 0 to 3600 and
         * wraps every hour). A session lasts about a minute, so the hour clock is plenty.
         */
        private fun daySeconds(ms: Long): Float {
            val cal = Calendar.getInstance().apply { timeInMillis = ms }
            return cal.get(Calendar.MINUTE) * 60f + cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f
        }

        private fun build(c: Context): RemoteViews {
            // The platform only knows how to play a drawn document from Android 15 (API 35) on.
            if (Build.VERSION.SDK_INT < 35) return RemoteViews(c.packageName, R.layout.widget_breathe_loading)
            val p = pattern(c)
            val started = Prefs.breatheStart(c)
            val live = started > 0L && System.currentTimeMillis() < started + sessionMs(c) + 1000L
            // a quarter second of lead: the push takes a moment to reach the launcher
            val start = if (live) daySeconds(started + 250L) else IDLE
            return try {
                drawn(c, p, start)
            } catch (t: Throwable) {
                // Say what went wrong in the widget itself, so it can be read off the home screen.
                RemoteViews(c.packageName, R.layout.widget_breathe_loading).apply {
                    setTextViewText(R.id.breathe_msg, "${t.javaClass.simpleName}: ${t.message}".take(300))
                }
            }
        }

        @RequiresApi(35)
        @SuppressLint("RestrictedApiAndroidX")
        private fun drawn(c: Context, p: BreathePattern, startDaySec: Float): RemoteViews {
            val doc = runBlocking {
                captureSingleRemoteDocument(
                    context = c,
                    // the profile that says "this document is for a home-screen widget"
                    profile = RcPlatformProfiles.WIDGETS_V6,
                ) { BreatheContent(p, 10f * c.resources.displayMetrics.density, 1.1f * c.resources.displayMetrics.density, startDaySec) }
            }
            val rv = RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(doc.bytes)).build())
            // the tap is an id action: register its PendingIntent under that id, as the launcher expects
            rv.setOnClickPendingIntent(
                TAP_ID,
                PendingIntent.getBroadcast(
                    c, 0, Intent(c, BreatheWidget::class.java).setAction(ACTION_TAP),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            return rv
        }

        /**
         * One still frame, for the in-app preview and the gallery: the widget at rest, the drawing half full.
         */
        fun preview(c: Context, w: Int, h: Int): Bitmap = Render.bitmap(w, h) {
            val ink = 0xFFF2F2EE.toInt()
            val p = pattern(c)
            val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111111.toInt() }
            drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), h * 0.16f, h * 0.16f, card)

            val m = minOf(w, h).toFloat()
            val cx = w / 2f
            val cy = h * 0.5f
            val maxR = m * 0.36f
            val level = 0.5f                                   // the resting pose
            val r = maxR * (0.42f + 0.58f * level)
            val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = m * 0.008f; color = ink }
            val faint = Paint(line).apply { color = p.art.accent.toArgb() }
            when (p.art) {
                BreatheArt.CALM -> for (i in 0 until 8) {
                    val a = Math.PI / 4 * i
                    val inner = maxR * (0.10f + 0.34f * level)
                    val outer = maxR * (0.34f + 0.66f * level)
                    drawLine(cx + inner * Math.cos(a).toFloat(), cy + inner * Math.sin(a).toFloat(),
                        cx + outer * Math.cos(a).toFloat(), cy + outer * Math.sin(a).toFloat(), line)
                }
                BreatheArt.FOCUS -> {
                    val open = 0.30f + 0.70f * level
                    for (f in floatArrayOf(0.14f, 0.28f, 0.42f, 0.57f, 0.71f, 0.85f, 1f)) {
                        val ww = r * f * open
                        drawOval(RectF(cx - ww, cy - r, cx + ww, cy + r), line)
                    }
                }
                BreatheArt.RELAX -> {
                    drawCircle(cx, cy, r, line)
                    val open = 0.25f + 0.75f * level
                    for (f in floatArrayOf(0.45f, 0.8f)) {
                        val ww = r * f * open
                        drawOval(RectF(cx - ww, cy - r, cx + ww, cy + r), faint)
                    }
                }
            }
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
                textSize = m * 0.07f; letterSpacing = 0.06f
            }
            val pad = m * 0.11f
            text.textAlign = Paint.Align.LEFT
            text.color = p.art.accent.toArgb()
            drawText(p.art.label, pad, pad + text.textSize, text)
            text.textAlign = Paint.Align.CENTER
            text.color = ink; text.alpha = 180
            drawText("TAP TO BREATHE", cx, h - pad, text)
        }
    }
}

/** 0 below zero, 1 above one, itself in between. */
private fun clamp01(x: RemoteFloat): RemoteFloat =
    x.isLessThan(0f.rf).select(0f.rf, x.isGreaterThan(1f.rf).select(1f.rf, x))

/** Smoothstep: 0 to 1 with a soft start and a soft end, so the breath eases instead of ramping. */
private fun ease(x: RemoteFloat): RemoteFloat = x * x * (3f.rf - 2f.rf * x)

/** A start time that is never inside a session: the document is at rest. */
private const val IDLE = -100_000f

/** How full the drawing sits when nobody is breathing with it. */
private const val REST_LEVEL = 0.5f

/** The id the launcher is told about when the widget is tapped: the id a launcher widget's first action uses. */
private const val TAP_ID: Int = PendingIntentAction.FIRST_ACTION_ID

/**
 * A click action that only says "id [TAP_ID] was pressed", with no PendingIntent inside the document.
 *
 * The library's own PendingIntentAction can't be used with the Android 16 widget profile: that profile's writer is
 * built without the place PendingIntents are collected, so writing one throws. Underneath, though, PendingIntentAction
 * is just this id action plus a table of intents, and the table is what RemoteViews.setOnClickPendingIntent is. The id
 * action class is internal to the library, so it is built by reflection; if the library renames it, this throws and
 * the widget shows the error (see build()).
 */
private fun tapAction(): RemoteAction {
    val k = Class.forName("androidx.compose.remote.creation.compose.action.HostIdAction")
    val ctor = k.getConstructor(Int::class.javaPrimitiveType, RemoteString::class.java)
    return ctor.newInstance(TAP_ID, null) as RemoteAction
}

/** Eight ray directions for Calm, as unit vectors (cos, sin) of 0, 45, 90 ... degrees. */
private val RAYS = (0 until 8).map { i -> Math.cos(Math.PI / 4 * i).toFloat() to Math.sin(Math.PI / 4 * i).toFloat() }

@Composable
@RemoteComposable
@SuppressLint("RestrictedApiAndroidX")
private fun BreatheContent(p: BreathePattern, textPx: Float, linePx: Float, startDaySec: Float) {
    val ink = Color(0xFFF2F2EE)
    val accent = p.art.accent

    // The tap: a click that tells the launcher "id TAP_ID was pressed". The launcher runs whatever PendingIntent was
    // registered for that id on the RemoteViews (see drawn()); the app then rebuilds this document with the start time.
    val tap = tapAction()

    // Seconds on the document's own hour clock, minus the baked start. At rest the start is far away.
    // (Only the float clock is used: the hour-of-day variable is an integer, and turning it into a float is not
    // something the Android 16 widget profile accepts.)
    val raw = RemoteTimeVariables.continuousSeconds - startDaySec.rf
    val since = raw.isLessThan(0f.rf).select(raw + 3600f.rf, raw)
    val sessionEnd = (p.cycles * p.total).toFloat().rf
    // 1 while a session runs, 0 otherwise
    val run: RemoteFloat = since.isLessThan(0f.rf).select(0f.rf, since.isGreaterThan(sessionEnd).select(0f.rf, 1f.rf))
    val running = run.isGreaterThan(0.5f.rf)

    // where we are in the cycle, in seconds, and the four boundaries between the phases
    val t = since % p.total.toFloat().rf
    val b1 = p.inhale.toFloat().rf
    val b2 = (p.inhale + p.holdIn).toFloat().rf
    val b3 = (p.inhale + p.holdIn + p.exhale).toFloat().rf
    val end = p.total.toFloat().rf

    // 0 empty, 1 full. A pattern with no hold has b2 equal to b1, so no phase of length zero is ever divided by.
    val breathedIn = ease(clamp01(t / b1))
    val breathedOut = ease(clamp01((t - b2) / p.exhale.toFloat().rf))
    val breathing = breathedIn - breathedOut
    val level = run * breathing + (1f.rf - run) * REST_LEVEL.rf

    val word: RemoteString =
        t.isLessThan(b1).select("INHALE".rs, t.isLessThan(b2).select("HOLD".rs, t.isLessThan(b3).select("EXHALE".rs, "HOLD".rs)))
    val phaseEnd = t.isLessThan(b1).select(b1, t.isLessThan(b2).select(b2, t.isLessThan(b3).select(b3, end)))
    val left = (phaseEnd - t + 0.9999f.rf).toRemoteInt().toRemoteString()

    RemoteBox(
        modifier = RemoteModifier.fillMaxSize().clickable(tap),
        contentAlignment = RemoteAlignment.Center,
    ) {
        RemoteCanvas(modifier = RemoteModifier.fillMaxSize()) {
            val corner = size.minDimension * 0.16f.rf
            drawRoundRect(
                paint = RemotePaint {
                    color = Color(0xFF111111).rc
                    style = RemotePaintingStyle.Fill
                },
                cornerRadius = RemoteOffset(corner, corner),
            )

            val line = RemotePaint {
                color = ink.rc
                style = RemotePaintingStyle.Stroke
                strokeWidth = linePx.rf
            }
            val faint = RemotePaint {
                color = accent.rc
                style = RemotePaintingStyle.Stroke
                strokeWidth = linePx.rf
            }
            val cx = size.width * 0.5f.rf
            val cy = size.height * 0.5f.rf
            val m = size.minDimension
            val maxR = m * 0.36f.rf
            val r = maxR * (0.42f.rf + 0.58f.rf * level)           // the drawing's radius, from small (empty) to full

            when (p.art) {
                BreatheArt.CALM -> {
                    // eight rays that draw in toward the middle on the out-breath
                    val inner = maxR * (0.10f.rf + 0.34f.rf * level)
                    val outer = maxR * (0.34f.rf + 0.66f.rf * level)
                    for ((dx, dy) in RAYS) {
                        drawLine(
                            paint = line,
                            start = RemoteOffset(cx + inner * dx.rf, cy + inner * dy.rf),
                            end = RemoteOffset(cx + outer * dx.rf, cy + outer * dy.rf),
                        )
                    }
                }
                BreatheArt.FOCUS -> {
                    // meridian lenses that open as the breath fills
                    val open = 0.30f.rf + 0.70f.rf * level
                    for (f in floatArrayOf(0.14f, 0.28f, 0.42f, 0.57f, 0.71f, 0.85f, 1f)) {
                        val w = r * (f.rf * open)
                        drawOval(
                            paint = line,
                            topLeft = RemoteOffset(cx - w, cy - r),
                            size = RemoteSize(w * 2f.rf, r * 2f.rf),
                        )
                    }
                }
                BreatheArt.RELAX -> {
                    // a circle with two lenses inside it that open the same way
                    drawCircle(paint = line, radius = r, center = RemoteOffset(cx, cy))
                    val open = 0.25f.rf + 0.75f.rf * level
                    for (f in floatArrayOf(0.45f, 0.8f)) {
                        val w = r * (f.rf * open)
                        drawOval(
                            paint = faint,
                            topLeft = RemoteOffset(cx - w, cy - r),
                            size = RemoteSize(w * 2f.rf, r * 2f.rf),
                        )
                    }
                }
            }

            val small = RemotePaint {
                color = accent.rc
                style = RemotePaintingStyle.Fill
                textSize = textPx.rf
            }
            val soft = RemotePaint {
                color = ink.copy(alpha = 0.7f).rc
                style = RemotePaintingStyle.Fill
                textSize = textPx.rf
            }
            val pad = m * 0.11f.rf
            // top left: which drawing; top right: seconds left in the phase while it runs
            drawAnchoredText(text = p.art.label.rs, anchorX = pad, anchorY = pad, paint = small, panX = (-1f).rf, panY = (-1f).rf)
            drawAnchoredText(
                text = running.select(left, "".rs),
                anchorX = size.width - pad, anchorY = pad, paint = small, panX = 1f.rf, panY = (-1f).rf,
            )
            // bottom: the word while it runs, the invitation while it rests
            drawAnchoredText(
                text = running.select(word, "TAP TO BREATHE".rs),
                anchorX = cx, anchorY = size.height - pad, paint = soft, panX = 0f.rf, panY = 1f.rf,
            )
        }
    }
}
