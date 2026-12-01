package com.wdgts.widgets

import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Build
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import androidx.compose.remote.creation.compose.capture.captureSingleRemoteDocument
import androidx.compose.remote.creation.compose.capture.toRemoteProfile
import androidx.compose.remote.creation.compose.layout.RemoteAlignment
import androidx.compose.remote.creation.compose.layout.RemoteBox
import androidx.compose.remote.creation.compose.layout.RemoteCanvas
import androidx.compose.remote.creation.compose.layout.RemoteComposable
import androidx.compose.remote.creation.compose.modifier.RemoteModifier
import androidx.compose.remote.creation.compose.modifier.fillMaxSize
import androidx.compose.remote.creation.compose.state.RemoteFloat
import androidx.compose.remote.creation.compose.state.RemotePaint
import androidx.compose.remote.creation.compose.state.RemotePaintingStyle
import androidx.compose.remote.creation.compose.state.RemoteTimeVariables
import androidx.compose.remote.creation.compose.state.rc
import androidx.compose.remote.creation.compose.state.rf
import androidx.compose.remote.creation.profile.RcPlatformProfiles
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.wdgts.R
import kotlinx.coroutines.runBlocking

/**
 * TEST WIDGET: does a drawn, time-driven animation play on this launcher?
 *
 * This is not a bitmap widget. It sends the launcher a small Remote Compose document (Android 15+ carries it inside a
 * RemoteViews) in which a circle's size is a formula of the clock. The launcher evaluates the formula every frame by
 * itself, so the app sleeps and nothing is re-pushed: the circle breathes in 4 s, holds 4 s, breathes out 4 s, holds
 * 4 s, then repeats.
 *
 * If it breathes smoothly: the real guided-breathing widget can be built on this.
 * If it sits still, or is blank: Remote Compose isn't played on this launcher; fall back to flipping frames.
 *
 * The 16 s cycle divides the hour exactly (3600 / 16 = 225), and the clock variable wraps every hour, so the loop
 * never jumps at the wrap.
 */
class BreatheTestWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = build(context)
        for (id in appWidgetIds) appWidgetManager.updateAppWidget(id, views)
    }

    @SuppressLint("RestrictedApiAndroidX")
    private fun build(context: Context): RemoteViews {
        // The platform only knows how to play a drawn document from Android 15 (API 35) on.
        if (Build.VERSION.SDK_INT < 35) return RemoteViews(context.packageName, R.layout.widget_breathe_loading)
        return drawn(context)
    }

    @RequiresApi(35)
    @SuppressLint("RestrictedApiAndroidX")
    private fun drawn(context: Context): RemoteViews {
        val doc = runBlocking {
            captureSingleRemoteDocument(
                context = context,
                // the profile that says "this document is for a home-screen widget"
                profile = RcPlatformProfiles.WIDGETS_V6.toRemoteProfile(),
            ) { BreatheContent() }
        }
        return RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(doc.bytes)).build())
    }
}

/** 0 below zero, 1 above one, itself in between. */
private fun clamp01(x: RemoteFloat): RemoteFloat =
    x.isLessThan(0f.rf).select(0f.rf, x.isGreaterThan(1f.rf).select(1f.rf, x))

/** Smoothstep: 0 to 1 with a soft start and a soft end, so the breath eases instead of ramping. */
private fun ease(x: RemoteFloat): RemoteFloat = x * x * (3f.rf - 2f.rf * x)

@Composable
@RemoteComposable
private fun BreatheContent() {
    RemoteBox(modifier = RemoteModifier.fillMaxSize(), contentAlignment = RemoteAlignment.Center) {
        RemoteCanvas(modifier = RemoteModifier.fillMaxSize()) {
            // Where we are in the 16 s cycle: 0-4 in, 4-8 hold full, 8-12 out, 12-16 hold empty.
            val t = RemoteTimeVariables.continuousSeconds % 16f.rf
            val breathedIn = ease(clamp01(t / 4f.rf))
            val breathedOut = ease(clamp01((t - 8f.rf) / 4f.rf))
            val level = breathedIn - breathedOut // 0 empty, 1 full

            val maxR = size.minDimension * 0.42f.rf
            val minR = size.minDimension * 0.16f.rf
            val radius = minR + (maxR - minR) * level

            // the full-breath outline, so you can see where the circle is heading
            drawCircle(
                paint = RemotePaint {
                    color = Color(0x80F2F2EE).rc
                    style = RemotePaintingStyle.Stroke
                    strokeWidth = 3f.rf
                },
                radius = maxR,
            )
            // the breath itself
            drawCircle(
                paint = RemotePaint {
                    color = Color(0xFFF2F2EE).rc
                    style = RemotePaintingStyle.Fill
                },
                radius = radius,
            )
        }
    }
}
