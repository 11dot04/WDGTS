package com.wdgts.widgets

import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import androidx.compose.remote.creation.compose.capture.captureSingleRemoteDocument
import androidx.compose.remote.creation.compose.layout.RemoteAlignment
import androidx.compose.remote.creation.compose.layout.RemoteBox
import androidx.compose.remote.creation.compose.layout.RemoteCanvas
import androidx.compose.remote.creation.compose.layout.RemoteComposable
import androidx.compose.remote.creation.compose.layout.RemoteOffset
import androidx.compose.remote.creation.compose.modifier.RemoteModifier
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
import com.wdgts.R
import com.wdgts.core.Prefs
import com.wdgts.core.Render
import kotlinx.coroutines.runBlocking

/**
 * A breathing pattern: seconds breathing in, holding full, breathing out, holding empty.
 *
 * The whole cycle must divide an hour exactly (3600 s). The launcher's clock variable wraps every hour, and a cycle
 * that divides it makes that wrap land on the start of a breath instead of cutting one in half.
 */
class BreathePattern(
    val name: String,
    val inhale: Int,
    val holdIn: Int,
    val exhale: Int,
    val holdOut: Int,
    val blurb: String,
) {
    val total: Int get() = inhale + holdIn + exhale + holdOut

    /** Breaths a minute at this pace. */
    val perMinute: Float get() = 60f / total

    /** "4·4·4·4": the four numbers as a person says them. */
    val spoken: String get() = "$inhale·$holdIn·$exhale·$holdOut"
}

val BREATHE_PATTERNS = listOf(
    BreathePattern("Box", 4, 4, 4, 4, "Four in, four held, four out, four held. Steady and even; good before something stressful."),
    BreathePattern("Calm", 5, 0, 5, 0, "Five in, five out: about six breaths a minute, the pace that tends to settle heart rate."),
    BreathePattern("Long out", 4, 0, 8, 0, "A short breath in and a long one out. The slow exhale is what quietens you down."),
    BreathePattern("4-7-8", 4, 7, 8, 1, "Four in, seven held, eight out, with a one second rest so the cycle lasts twenty."),
)

/**
 * The breathing widget. It is not a bitmap: it sends the launcher a small drawn document (Remote Compose, which
 * Android 15 and up carries inside a RemoteViews) in which the circle's size, the word and the countdown are formulas
 * of the clock. The launcher evaluates them every frame by itself, so the app sleeps and nothing is re-pushed.
 *
 * Always on: glance at it at any moment and breathe with the circle. Choosing a different pattern in the app rebuilds
 * the document with that pattern's numbers.
 */
class BreatheWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = build(context)
        for (id in appWidgetIds) appWidgetManager.updateAppWidget(id, views)
    }

    companion object {
        fun pattern(c: Context): BreathePattern = BREATHE_PATTERNS[Prefs.breathePattern(c).coerceIn(0, BREATHE_PATTERNS.lastIndex)]

        /** Rebuild every placed Breathe widget, after the pattern changed. */
        fun refreshAll(c: Context) {
            val m = AppWidgetManager.getInstance(c)
            val ids = m.getAppWidgetIds(ComponentName(c, BreatheWidget::class.java))
            if (ids.isEmpty()) return
            val views = build(c)
            for (id in ids) m.updateAppWidget(id, views)
        }

        private fun build(c: Context): RemoteViews {
            // The platform only knows how to play a drawn document from Android 15 (API 35) on.
            if (Build.VERSION.SDK_INT < 35) return RemoteViews(c.packageName, R.layout.widget_breathe_loading)
            return drawn(c, pattern(c))
        }

        @RequiresApi(35)
        @SuppressLint("RestrictedApiAndroidX")
        private fun drawn(c: Context, p: BreathePattern): RemoteViews {
            val doc = runBlocking {
                captureSingleRemoteDocument(
                    context = c,
                    // the profile that says "this document is for a home-screen widget"
                    profile = RcPlatformProfiles.WIDGETS_V6,
                ) { BreatheContent(p, 13f * c.resources.displayMetrics.density) }
            }
            return RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(doc.bytes)).build())
        }

        /**
         * One still frame, for the in-app preview and the gallery: the same card, a breath a little over half in,
         * with the word and the count it would show.
         */
        fun preview(c: Context, w: Int, h: Int): Bitmap = Render.bitmap(w, h) {
            val ink = 0xFFF2F2EE.toInt()
            val p = pattern(c)
            val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111111.toInt() }
            drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), h * 0.18f, h * 0.18f, card)

            val areaH = h * 0.70f
            val minDim = minOf(w.toFloat(), areaH)
            val cx = w / 2f
            val cy = h * 0.08f + areaH / 2f
            val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = h * 0.014f; color = ink; alpha = 110
            }
            drawCircle(cx, cy, minDim * 0.46f, ring)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink }
            drawCircle(cx, cy, minDim * (0.18f + (0.46f - 0.18f) * 0.62f), fill)

            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textSize = h * 0.085f; textAlign = Paint.Align.CENTER; letterSpacing = 0.06f
            }
            drawText("INHALE · ${p.inhale - 1}", cx, h * 0.92f, text)
        }
    }
}

/** 0 below zero, 1 above one, itself in between. */
private fun clamp01(x: RemoteFloat): RemoteFloat =
    x.isLessThan(0f.rf).select(0f.rf, x.isGreaterThan(1f.rf).select(1f.rf, x))

/** Smoothstep: 0 to 1 with a soft start and a soft end, so the breath eases instead of ramping. */
private fun ease(x: RemoteFloat): RemoteFloat = x * x * (3f.rf - 2f.rf * x)

/**
 * How much of the drawing the widget includes. The Android 16 launcher shows a red warning triangle for a document it
 * can't play, and it doesn't say which part. If you see one, lower this by one and rebuild; the stage that works is
 * the one the launcher can play.
 *
 *   1  the card and the breathing circle (what the first test did, plus a rounded card)
 *   2  + the word (INHALE / HOLD / EXHALE), picked by the clock
 *   3  + the whole seconds left in the phase (4, 3, 2, 1)
 */
private const val STAGE = 3

@Composable
@RemoteComposable
@SuppressLint("RestrictedApiAndroidX")
private fun BreatheContent(p: BreathePattern, textPx: Float) {
    val ink = Color(0xFFF2F2EE)

    // Where we are in the cycle, in seconds, and the four boundaries between the phases.
    val t = RemoteTimeVariables.continuousSeconds % p.total.toFloat().rf
    val b1 = p.inhale.toFloat().rf
    val b2 = (p.inhale + p.holdIn).toFloat().rf
    val b3 = (p.inhale + p.holdIn + p.exhale).toFloat().rf
    val end = p.total.toFloat().rf

    // 0 empty, 1 full. In-breath eases up from 0 to b1; out-breath eases down from b2 to b3. A pattern with no hold has
    // b2 equal to b1, so the out-breath starts as the in-breath ends; no phase of length zero is ever divided by.
    val breathedIn = ease(clamp01(t / b1))
    val breathedOut = ease(clamp01((t - b2) / p.exhale.toFloat().rf))
    val level = breathedIn - breathedOut

    // The word, and the whole seconds left in this phase.
    val word: RemoteString =
        t.isLessThan(b1).select("INHALE".rs, t.isLessThan(b2).select("HOLD".rs, t.isLessThan(b3).select("EXHALE".rs, "HOLD".rs)))
    val phaseEnd = t.isLessThan(b1).select(b1, t.isLessThan(b2).select(b2, t.isLessThan(b3).select(b3, end)))
    val left = (phaseEnd - t + 0.9999f.rf).toRemoteInt().toRemoteString()
    val label: RemoteString = if (STAGE >= 3) word + " · ".rs + left else word

    // Everything is drawn on one canvas, as in the first test: no text component, no layout beyond the box.
    RemoteBox(modifier = RemoteModifier.fillMaxSize(), contentAlignment = RemoteAlignment.Center) {
        RemoteCanvas(modifier = RemoteModifier.fillMaxSize()) {
            val corner = size.minDimension * 0.16f.rf
            drawRoundRect(
                paint = RemotePaint {
                    color = Color(0xFF111111).rc
                    style = RemotePaintingStyle.Fill
                },
                cornerRadius = RemoteOffset(corner, corner),
            )

            val maxR = size.minDimension * 0.36f.rf
            val minR = size.minDimension * 0.14f.rf
            val radius = minR + (maxR - minR) * level

            // the full-breath outline, so you can see where the circle is heading
            drawCircle(
                paint = RemotePaint {
                    color = ink.copy(alpha = 0.45f).rc
                    style = RemotePaintingStyle.Stroke
                    strokeWidth = 3f.rf
                },
                radius = maxR,
            )
            // the breath itself
            drawCircle(
                paint = RemotePaint {
                    color = ink.rc
                    style = RemotePaintingStyle.Fill
                },
                radius = radius,
            )

            if (STAGE >= 2) {
                drawAnchoredText(
                    text = label,
                    anchorX = size.width * 0.5f.rf,
                    anchorY = size.height * 0.92f.rf,
                    paint = RemotePaint {
                        color = ink.rc
                        style = RemotePaintingStyle.Fill
                        textSize = textPx.rf
                    },
                )
            }
        }
    }
}
