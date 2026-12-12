package com.wdgts.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.rememberCoroutineScope
import com.wdgts.hud.HudInk

// ==========================================================
// ONBOARDING
// Five short steps, shown once: welcome, access, place, widgets, done. Each is a poster in the same language as the rest
// of the app: a gradient in its own hue, a huge light title at the bottom whose arrow goes back a step, the step's
// content above it and one button to go on. Skip is always there.
// ==========================================================
private const val LAST_STEP = 4
private val STEP_TITLES = listOf("WDGTS", "Access", "Place", "Widgets", "Done")
private val STEP_HUES = listOf(215f, 232f, 195f, 28f, 150f)

@Composable
fun WOnboarding(ssTick: Int, onDone: () -> Unit) {
    var step by rememberSaveable { mutableStateOf(0) }
    BackHandler(enabled = step > 0) { step-- }

    AnimatedContent(
        targetState = step,
        transitionSpec = {
            val forward = targetState > initialState
            (slideInHorizontally(WMotion.spatial()) { if (forward) it / 4 else -it / 4 } + fadeIn(WMotion.effects())) togetherWith
                (slideOutHorizontally(WMotion.spatial()) { if (forward) -it / 4 else it / 4 } + fadeOut(WMotion.fastEffects()))
        },
        label = "onboarding",
    ) { s ->
        OnboardingPage(
            s, ssTick,
            onBack = { if (step > 0) step-- },
            onNext = { if (s >= LAST_STEP) onDone() else step++ },
            onSkip = onDone,
        )
    }
}

@Composable
private fun OnboardingPage(s: Int, ssTick: Int, onBack: () -> Unit, onNext: () -> Unit, onSkip: () -> Unit) {
    val p = LocalW.current
    val tint = remember(s, p.dark) { tintFor(STEP_HUES[s], p.dark) }
    val m = rememberPosterMetrics()

    BoxWithConstraints(
        Modifier.fillMaxSize().posterBackdrop(STEP_HUES[s], p.dark),
    ) {
        val w = maxWidth.value
        val plan = remember(s) { posterPlan(STEP_TITLES[s], arrow = s > 0) }
        val size = remember(plan, w, m) { fitPosterSize(plan, w, m.widthOf) }
        val titleH = posterBoxHeight(plan, size, m)

        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // progress, and the way out
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    for (i in 0..LAST_STEP) {
                        val tw by animateDpAsState(if (i == s) 34.dp else 14.dp, WMotion.fastSpatial(), label = "tick")
                        Box(
                            Modifier.height(4.dp).width(tw).clip(CircleShape)
                                .background(if (i == s) tint.ink else tint.ink.copy(alpha = if (i < s) 0.7f else 0.25f)),
                        )
                    }
                }
                if (s < LAST_STEP) {
                    Text(
                        "SKIP", style = wMono(12, tint.ink, FontWeight.Bold, 2f),
                        modifier = Modifier.clip(CircleShape).clickable { onSkip() }.padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }

            // the step: it runs the full height, down behind the button and the title, and thins out there
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val zone = titleH + 96f
                val stepScroll = rememberScrollState()
                Column(
                    Modifier.fillMaxSize().fadeEdges(top = 14.dp, bottom = zone.dp, topAmount = { stepScroll.value / 28f })
                        .verticalScroll(stepScroll).padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (s) {
                        0 -> Welcome(tint, STEP_HUES[0], p.dark)
                        1 -> StepAccess(ssTick, tint)
                        2 -> StepPlace(tint)
                        3 -> StepWidgets(tint)
                        else -> Finished(tint)
                    }
                    // so the last card can scroll up clear of the button
                    Spacer(Modifier.height(zone.dp))
                }
                // the way on
                Row(
                    Modifier.align(Alignment.BottomEnd).fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = (titleH + 12f).dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    WButton(when (s) { 0 -> "Begin"; LAST_STEP -> "Open WDGTS"; else -> "Continue" }, onNext)
                }
            }
        }

        // the title, whose arrow goes back a step
        PosterTitle(plan, size, m, tint.ink, tint.accent, onBack, Modifier.align(Alignment.BottomStart))
    }
}

@Composable
private fun Body(text: String, tint: WTint) {
    Text(text, style = wBody(16, 500, tint.ink.copy(alpha = 0.85f), 23))
}

@Composable
private fun Welcome(tint: WTint, hue: Float, dark: Boolean) {
    Text("WIDGETS THAT TALK", style = wMono(11, tint.soft, FontWeight.Bold, 1.8f))
    Body(
        "A few quiet widgets for your home screen: a HUD, the panchang, streaks, music, countdowns and more. " +
            "Three short steps and you are set.",
        tint,
    )
    // the real HUD, writing in the ink that reads on this page
    val ink = if (backdropLuma(hue, dark, 0.35f, 0.30f) > 0.40f) HudInk.DARK else HudInk.LIGHT
    WidgetImage(Kinds.Hud, Modifier.fillMaxWidth().aspectRatio(Kinds.Hud.ratio), radius = 26.dp, plain = true, ink = ink)
}

@Composable
private fun StepAccess(ssTick: Int, tint: WTint) {
    Text("STEP 1 OF 3", style = wMono(11, tint.soft, FontWeight.Bold, 1.8f))
    Body(
        "The HUD and the music widgets read what your phone is already showing: the player, missed calls, your next event. " +
            "Grant what you want; everything else keeps working without it.",
        tint,
    )
    AccessBlocks(ssTick)
}

@Composable
private fun StepPlace(tint: WTint) {
    Text("STEP 2 OF 3", style = wMono(11, tint.soft, FontWeight.Bold, 1.8f))
    Body("The panchang finds sunrise, and the tithi at sunrise, for one point on the map. Pick a city or type your own.", tint)
    LocationEditor()
}

@Composable
private fun StepWidgets(tint: WTint) {
    val c = LocalContext.current
    Text("STEP 3 OF 3", style = wMono(11, tint.soft, FontWeight.Bold, 1.8f))
    Body("Add a few now, or all of them later from Add widgets on the home screen. Each preview is the real widget.", tint)
    for (kind in listOf(Kinds.Hud, Kinds.Tithi, Kinds.Streaks, Kinds.MusicRound, Kinds.CountdownSwiss, Kinds.Wiki)) {
        WidgetCard(kind) { pinWidget(c, kind) }
    }
}

@Composable
private fun Finished(tint: WTint) {
    Text("ALL SET", style = wMono(11, tint.soft, FontWeight.Bold, 1.8f))
    Body("Every setting is one pull away on its widget's screen: drag the title up, and the widget stays put and live while you change it.", tint)
}

// ==========================================================
// SHAPE PILE
// Eight Material 3 Expressive shapes in WDGTS's colours, turning slowly at their own speeds.
// ==========================================================
private class Piece(val poly: RoundedPolygon, val x: Float, val y: Float, val r: Float, val tone: Int, val spin: Float)

private fun RoundedPolygon.unitPath(): Path {
    val path = Path()
    var started = false
    for (c in Morph(this, this).asCubics(0f)) {
        if (!started) { path.moveTo(c.anchor0X, c.anchor0Y); started = true }
        path.cubicTo(c.control0X, c.control0Y, c.control1X, c.control1Y, c.anchor1X, c.anchor1Y)
    }
    path.close()
    return path
}

@Composable
private fun ShapePile(modifier: Modifier = Modifier) {
    val p = LocalW.current
    val turn = if (WMotion.enabled) {
        val t by rememberInfiniteTransition(label = "pile").animateFloat(
            0f, 360f, infiniteRepeatable(tween(60000, easing = LinearEasing)), label = "pileTurn",
        )
        t
    } else 0f
    val pieces = remember {
        listOf(
            Piece(Poly.Cookie9, 0.30f, 0.50f, 0.30f, 0, 1f),
            Piece(Poly.Sunny, 0.64f, 0.34f, 0.21f, 1, -1.5f),
            Piece(Poly.Flower, 0.76f, 0.68f, 0.25f, 2, 0.8f),
            Piece(Poly.Puffy, 0.46f, 0.84f, 0.17f, 3, -1f),
            Piece(Poly.SoftBurst, 0.90f, 0.22f, 0.14f, 0, 2f),
            Piece(Poly.Cookie6, 0.10f, 0.16f, 0.12f, 2, -0.7f),
            Piece(Poly.Pentagon, 0.52f, 0.10f, 0.10f, 0, 1f),
            Piece(Poly.Cookie12, 0.92f, 0.92f, 0.11f, 1, -1f),
        ).map { it to it.poly.unitPath() }
    }
    Canvas(modifier) {
        val u = size.minDimension
        for ((piece, path) in pieces) {
            val color: Color = when (piece.tone) { 0 -> p.acid; 1 -> p.ink; 2 -> p.surface; else -> p.outline }
            translate(size.width * piece.x, size.height * piece.y) {
                rotate(turn * piece.spin, Offset.Zero) {
                    scale(u * piece.r, u * piece.r, Offset.Zero) {
                        drawPath(path, color)
                    }
                }
            }
        }
    }
}
