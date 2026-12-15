@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class, androidx.compose.ui.text.ExperimentalTextApi::class)

package com.wdgts.ui

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.circle
import androidx.graphics.shapes.star
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.util.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// ==========================================================
// TYPE STYLES (all read the palette, so they follow light, dark and Material You)
// ==========================================================
@Composable
fun wDisplay(size: Int, color: Color = LocalW.current.ink, wdth: Float = 118f, lineHeight: Int = (size * 1.05f).toInt(), spacing: Float = -1f): TextStyle {
    val c = LocalContext.current
    return TextStyle(
        fontFamily = WFonts.display(c, wdth), fontWeight = FontWeight.Black, fontSize = size.sp,
        lineHeight = lineHeight.sp, letterSpacing = spacing.sp, color = color,
    )
}

@Composable
fun wBody(size: Int = 15, weight: Int = 500, color: Color = LocalW.current.ink, lineHeight: Int = (size * 1.3f).toInt()): TextStyle {
    val c = LocalContext.current
    return TextStyle(
        fontFamily = WFonts.body(c, weight), fontWeight = FontWeight(weight), fontSize = size.sp,
        lineHeight = lineHeight.sp, color = color,
    )
}

@Composable
fun wMono(size: Int = 11, color: Color = LocalW.current.soft, weight: FontWeight = FontWeight.Medium, spacing: Float = 1.2f): TextStyle {
    val c = LocalContext.current
    return TextStyle(
        fontFamily = WFonts.mono(c), fontWeight = weight, fontSize = size.sp,
        lineHeight = (size * 1.35f).sp, letterSpacing = spacing.sp, color = color,
    )
}

/** Shrinks the size until the text fits on one line (same idea as microtag's FitText). */
@Composable
fun FitText(text: String, style: TextStyle, modifier: Modifier = Modifier, minSize: TextUnit = 14.sp) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val fitted = remember(text, style, maxW) {
            val ratio = if (style.lineHeight.isSpecified && style.fontSize.isSpecified) style.lineHeight.value / style.fontSize.value else 0f
            fun at(size: Float) = style.copy(fontSize = size.sp, lineHeight = if (ratio > 0f) (size * ratio).sp else style.lineHeight)
            var size = style.fontSize.value
            while (size > minSize.value) {
                val w = measurer.measure(text = AnnotatedString(text), style = at(size), softWrap = false).size.width
                if (w <= maxW) break
                size *= 0.96f
            }
            at(size.coerceAtLeast(minSize.value))
        }
        Text(text, style = fitted, softWrap = false, maxLines = 1)
    }
}

// ==========================================================
// SHAPES
// ==========================================================

/** A rounded rectangle that opens every corner to a full round as t goes 0 to 1 (a pressed button in a connected group). */
class PressCornerShape(
    private val tl: Dp, private val tr: Dp, private val br: Dp, private val bl: Dp, private val t: Float,
    /** Where the corners end up at t = 1: this radius (the outer corners of a list), or a full round when null. */
    private val to: Dp? = null,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val full = min(size.width, size.height) / 2f
        val end = if (to != null) with(density) { to.toPx() }.coerceAtMost(full) else full
        fun r(d: Dp): CornerRadius {
            val from = with(density) { d.toPx() }.coerceAtMost(full)
            // a spring can swing t a little past 0 and 1: never a negative radius
            val v = (from + (end - from) * t).coerceIn(0f, full)
            return CornerRadius(v, v)
        }
        return Outline.Rounded(RoundRect(0f, 0f, size.width, size.height, r(tl), r(tr), r(br), r(bl)))
    }
}

/** 0 at rest, 1 while pressed, on a spring. */
@Composable
fun pressMorph(source: InteractionSource): Float {
    val pressed by source.collectIsPressedAsState()
    val t by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = if (WMotion.enabled) spring(dampingRatio = 0.55f, stiffness = 650f) else snap(),
        label = "pressMorph",
    )
    return t
}

/** Corner radii (tl, tr, br, bl) for a row in a stacked group: big on the outside, tight where rows meet. */
fun groupCorners(index: Int, count: Int): List<Dp> {
    val top = if (index == 0) 22.dp else 6.dp
    val bottom = if (index == count - 1) 22.dp else 6.dp
    return listOf(top, top, bottom, bottom)
}

/** The Material 3 Expressive family of shapes, on the stable graphics-shapes library. All centred on 0,0 with radius 1. */
object Poly {
    val Circle: RoundedPolygon = RoundedPolygon.circle(numVertices = 8)
    val Sunny: RoundedPolygon = RoundedPolygon.star(8, innerRadius = 0.8f, rounding = CornerRounding(0.15f))
    val Cookie9: RoundedPolygon = RoundedPolygon.star(9, innerRadius = 0.8f, rounding = CornerRounding(0.5f))
    val Cookie6: RoundedPolygon = RoundedPolygon.star(6, innerRadius = 0.75f, rounding = CornerRounding(0.5f))
    val Cookie12: RoundedPolygon = RoundedPolygon.star(12, innerRadius = 0.8f, rounding = CornerRounding(0.5f))
    val Pentagon: RoundedPolygon = RoundedPolygon(numVertices = 5, rounding = CornerRounding(0.17f))
    val Flower: RoundedPolygon = RoundedPolygon.star(8, innerRadius = 0.6f, rounding = CornerRounding(0.5f), innerRounding = CornerRounding.Unrounded)
    val Puffy: RoundedPolygon = RoundedPolygon.star(6, innerRadius = 0.72f, rounding = CornerRounding(0.55f), innerRounding = CornerRounding(0.4f))
    val SoftBurst: RoundedPolygon = RoundedPolygon.star(10, innerRadius = 0.65f, rounding = CornerRounding(0.1f), innerRounding = CornerRounding(0.2f))
}

/** A [Shape] that is a morph between two polygons at `progress` (0 = first, 1 = second). */
class MorphShape(private val morph: Morph, private val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        var started = false
        for (c in morph.asCubics(progress.coerceIn(0f, 1f))) {
            if (!started) { path.moveTo(c.anchor0X, c.anchor0Y); started = true }
            path.cubicTo(c.control0X, c.control0Y, c.control1X, c.control1Y, c.anchor1X, c.anchor1Y)
        }
        path.close()
        val matrix = Matrix()
        matrix.scale(size.width / 2f, size.height / 2f)
        matrix.translate(1f, 1f)
        path.transform(matrix)
        return Outline.Generic(path)
    }
}

fun View.tick() {
    if (UiPrefs.haptics) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
}

// ==========================================================
// MICROGRAPHICS
// Tiny technical marks, drawn in code so they take any colour. The "Micrographics" switch turns them off.
// ==========================================================

/** Three crossing strokes: the six-ray star the HUD uses where a plain dot would go. */
@Composable
fun SixRay(modifier: Modifier = Modifier, color: Color = LocalW.current.ink, dp: Dp = 10.dp) {
    Canvas(modifier.size(dp)) {
        val r = this.size.minDimension / 2f
        val c = center
        for (i in 0 until 3) {
            val a = i * PI / 3.0
            val dx = (cos(a) * r).toFloat()
            val dy = (sin(a) * r).toFloat()
            drawLine(color, Offset(c.x - dx, c.y - dy), Offset(c.x + dx, c.y + dy), strokeWidth = this.size.minDimension * 0.17f, cap = StrokeCap.Round)
        }
    }
}

/** A section label: star, mono caps, a hairline that runs out to the edge, and how many rows follow. */
@Composable
fun WLabel(text: String, modifier: Modifier = Modifier, count: Int? = null) {
    val p = LocalW.current
    Row(
        modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (UiPrefs.micro) Box(Modifier.size(6.dp).background(p.ink))
        Text(text.uppercase(), style = wMono(11, p.soft, FontWeight.Bold, 1.6f))
        Box(Modifier.weight(1f).height(1.dp).background(p.outline))
        if (count != null) Text(count.toString().padStart(2, '0'), style = wMono(11, p.soft, FontWeight.Medium, 1f))
    }
}

/** label ........ value, as a printed spec sheet. */
@Composable
fun SpecLine(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = LocalW.current.ink) {
    val p = LocalW.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Text(label.uppercase(), style = wMono(11, p.soft))
        Box(
            Modifier.weight(1f).height(10.dp).padding(horizontal = 6.dp).drawBehind {
                drawLine(
                    p.outline, Offset(0f, size.height - 2f), Offset(size.width, size.height - 2f), strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 7f)),
                )
            },
        )
        Text(value.uppercase(), style = wMono(11, valueColor, FontWeight.Bold))
    }
}

/** 24 ticks, one per hour; the current hour is long and in the accent. */
@Composable
fun HoursScale(hourNow: Int, modifier: Modifier = Modifier) {
    val p = LocalW.current
    Canvas(modifier.fillMaxWidth().height(22.dp)) {
        val gap = size.width / 24f
        for (h in 0 until 24) {
            val x = gap * (h + 0.5f)
            val now = h == hourNow
            val major = h % 6 == 0
            val top = if (now) 0f else if (major) size.height * 0.35f else size.height * 0.6f
            drawLine(
                if (now) p.acidText else if (major) p.ink else p.outline,
                Offset(x, top), Offset(x, size.height), strokeWidth = if (now) 5f else 3f, cap = StrokeCap.Round,
            )
        }
    }
}

// ==========================================================
// FRAME
// The same frame as microtag's sub screens: no top bar, content scrolls edge to edge and fades under the status
// bar, predictive back shrinks and rounds the whole page. The back button is WDGTS's own: a mono pill (the HUD's
// action-pill language) floating bottom-left where the thumb is.
// ==========================================================
// ==========================================================
// SCREEN FRAME: the poster and the settings sheet
// Every detail screen is a poster (a soft gradient in its widget's own hue, the widget at real size, a huge light
// title bottom-anchored) with its settings in a sheet underneath. Pull the title up and the sheet rises over the poster;
// the title and widget fold up into a header on top while the settings scroll below, so a setting and its effect are
// on screen together. Pull the sheet down, or press back, and the poster comes back.
// ==========================================================

/** The two colours a screen's atmosphere runs between, an accent for the arrow, and the ink that reads on them. */
@Immutable
class WTint(val top: Color, val bottom: Color, val accent: Color, val ink: Color, val soft: Color)

/** A tint from a hue: a muted mid-tone at the top easing to near-white (or near-black) at the bottom. */
fun tintFor(hue: Float, dark: Boolean): WTint =
    if (!dark) WTint(
        top = Color.hsl(hue, 0.24f, 0.55f), bottom = Color.hsl(hue, 0.05f, 0.95f), accent = Color.hsl(hue, 0.38f, 0.40f),
        ink = Color(0xFF0A0A0A), soft = Color(0xFF4A4F52),
    ) else WTint(
        top = Color.hsl(hue, 0.30f, 0.22f), bottom = Color.hsl(hue, 0.10f, 0.06f), accent = Color.hsl(hue, 0.45f, 0.64f),
        ink = Color(0xFFF2F2EE), soft = Color(0xFFA6ABAE),
    )

/** One tile of film grain: grey noise around mid-grey, drawn over the gradient in Overlay so it lightens and darkens it a little. */
private val GrainTile: androidx.compose.ui.graphics.ImageBitmap by lazy {
    val n = 256
    val rnd = java.util.Random(7)
    val px = IntArray(n * n) {
        val v = (128 + rnd.nextGaussian() * 40).toInt().coerceIn(0, 255)
        (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    }
    android.graphics.Bitmap.createBitmap(px, n, n, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}

/**
 * A poster's atmosphere: a gradient in the screen's hue that runs on a diagonal from a warm, saturated corner (the hue
 * pushed 38 degrees round the wheel) into the page, with film grain over it. Dark: a black bloom from the bottom-left, so the
 * light survives only as a rim round it and the title sits on black. Light: the colour is pushed into the top corner and
 * the page fades to near-white where the title is, with a pale second bloom at the top-left. The grain is fine noise in
 * Overlay, so it shows in the mid-tones, where a gradient would otherwise band, and hardly at all in the blacks.
 */
fun Modifier.posterBackdrop(hue: Float, dark: Boolean): Modifier = this.drawWithCache {
    val w = size.width
    val h = size.height
    fun hsl(dh: Float, s: Float, l: Float, a: Float = 1f) = Color.hsl(((hue + dh) % 360f + 360f) % 360f, s, l, a)
    val layers: List<Brush> = if (dark) listOf(
        Brush.linearGradient(
            0f to hsl(38f, 0.85f, 0.46f), 0.45f to hsl(0f, 0.80f, 0.34f), 1f to hsl(-30f, 0.70f, 0.12f),
            start = Offset(w, 0f), end = Offset(0f, h),
        ),
        Brush.radialGradient(
            0f to Color(0xFF040405), 0.50f to Color(0xFF040405), 0.80f to Color(0xFF040405).copy(alpha = 0.62f), 1f to Color.Transparent,
            center = Offset(w * 0.02f, h * 1.02f), radius = h * 0.98f,
        ),
    ) else listOf(
        Brush.linearGradient(
            0f to hsl(38f, 0.78f, 0.60f), 0.38f to hsl(0f, 0.55f, 0.78f), 0.72f to hsl(0f, 0.18f, 0.93f), 1f to hsl(0f, 0.04f, 0.97f),
            start = Offset(w, 0f), end = Offset(w * 0.1f, h),
        ),
        Brush.radialGradient(
            0f to hsl(-40f, 0.65f, 0.72f, 0.55f), 1f to Color.Transparent,
            center = Offset(0f, h * 0.16f), radius = w * 0.75f,
        ),
    )
    val shader = androidx.compose.ui.graphics.ImageShader(
        GrainTile, androidx.compose.ui.graphics.TileMode.Repeated, androidx.compose.ui.graphics.TileMode.Repeated,
    )
    shader.setLocalMatrix(android.graphics.Matrix().apply { setScale(1.6f, 1.6f) })
    val grain = androidx.compose.ui.graphics.ShaderBrush(shader)
    onDrawBehind {
        for (b in layers) drawRect(b)
        drawRect(grain, alpha = if (dark) 0.55f else 0.42f, blendMode = androidx.compose.ui.graphics.BlendMode.Overlay)
    }
}

/**
 * How light the backdrop is at a point (fx, fy as fractions of the screen): the same gradients [posterBackdrop] draws, sampled
 * instead of painted, without the grain. It is what a see-through widget (the HUD) picks its ink from, so the ink follows the
 * page it is really on. [aspect] is width over height.
 */
fun backdropLuma(hue: Float, dark: Boolean, fx: Float, fy: Float, aspect: Float = 0.46f): Float {
    fun hsl(dh: Float, s: Float, l: Float) = Color.hsl(((hue + dh) % 360f + 360f) % 360f, s, l)
    fun ramp(t: Float, vararg st: Pair<Float, Color>): Color {
        if (t <= st.first().first) return st.first().second
        for (i in 1 until st.size) if (t <= st[i].first) {
            val (p0, c0) = st[i - 1]
            val (p1, c1) = st[i]
            return androidx.compose.ui.graphics.lerp(c0, c1, (t - p0) / (p1 - p0))
        }
        return st.last().second
    }
    val x = fx * aspect
    val y = fy
    val sx = aspect
    val ex = if (dark) 0f else aspect * 0.1f
    val dx = ex - sx
    val t = (((x - sx) * dx + y) / (dx * dx + 1f)).coerceIn(0f, 1f)
    var c = if (dark) ramp(t, 0f to hsl(38f, 0.85f, 0.46f), 0.45f to hsl(0f, 0.80f, 0.34f), 1f to hsl(-30f, 0.70f, 0.12f))
    else ramp(t, 0f to hsl(38f, 0.78f, 0.60f), 0.38f to hsl(0f, 0.55f, 0.78f), 0.72f to hsl(0f, 0.18f, 0.93f), 1f to hsl(0f, 0.04f, 0.97f))
    if (dark) {
        val d = kotlin.math.hypot(x - aspect * 0.02f, y - 1.02f) / 0.98f
        val a = when {
            d <= 0.5f -> 1f
            d <= 0.8f -> 1f - (d - 0.5f) / 0.3f * 0.38f
            d < 1f -> 0.62f * (1f - (d - 0.8f) / 0.2f)
            else -> 0f
        }
        c = androidx.compose.ui.graphics.lerp(c, Color(0xFF040405), a)
    } else {
        val d = kotlin.math.hypot(x, y - 0.16f) / (aspect * 0.75f)
        c = androidx.compose.ui.graphics.lerp(c, hsl(-40f, 0.65f, 0.72f), 0.55f * (1f - d.coerceIn(0f, 1f)))
    }
    return c.luminance()
}

/**
 * Fades scrolling content out toward its top and/or bottom edge, so it never ends in a hard line: over [top] at the top, and
 * over [bottom] at the bottom, where it thins out in two steps. It masks the content itself, so it works on any backdrop.
 */
fun Modifier.fadeEdges(top: Dp = 0.dp, bottom: Dp = 0.dp, topAmount: () -> Float = { 1f }): Modifier = this
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val t = top.toPx() * topAmount().coerceIn(0f, 1f)     // the top fades in as the content scrolls under it, not before
        val b = bottom.toPx()
        if (t > 0f) {
            drawRect(
                Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = 0f, endY = t),
                size = androidx.compose.ui.geometry.Size(size.width, t), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
            )
        }
        if (b > 0f) {
            drawRect(
                Brush.verticalGradient(
                    0f to Color.Black, 0.6f to Color.Black.copy(alpha = 0.45f), 1f to Color.Transparent,
                    startY = size.height - b, endY = size.height,
                ),
                topLeft = Offset(0f, size.height - b), size = androidx.compose.ui.geometry.Size(size.width, b),
                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
            )
        }
    }

/** Each widget has its own hue; the app's own screens share a quiet blue. */
fun hueFor(title: String?): Float = when (title?.lowercase()) {
    "panchang" -> 195f
    "streaks" -> 22f
    "countdown" -> 262f
    "sports" -> 140f
    "music" -> 303f
    "study" -> 343f
    "wikipedia" -> 215f
    "breathe" -> 168f
    "hud", "complications", "test", "chips", "ranking", "remote" -> 218f
    "home" -> 212f
    else -> 232f
}

/** Where the settings sheet is: 0 closed (the poster shows), 1 open (the sheet covers all but the docked header). */
class SheetControl(private val anim: Animatable<Float, AnimationVector1D>, private val scope: CoroutineScope) {
    val fraction: Float get() = anim.value

    /** Screen height in px, set by the frame. */
    var screenPx by mutableFloatStateOf(1f)

    /** Where the open sheet's top edge sits (just under the docked header), set by the poster. */
    var dockPx by mutableFloatStateOf(0f)

    private val travel: Float get() = (screenPx - dockPx).coerceAtLeast(1f)

    /** A drag of [dy] px (up is negative) moves the sheet with the finger. */
    fun dragBy(dy: Float) {
        scope.launch { anim.snapTo((anim.value - dy / travel).coerceIn(0f, 1f)) }
    }

    /** On release: a flick decides, otherwise whichever end is nearer. */
    fun settle(velocity: Float) {
        val target = when {
            velocity < -600f -> 1f
            velocity > 600f -> 0f
            else -> if (anim.value > 0.5f) 1f else 0f
        }
        scope.launch { anim.animateTo(target, spring(dampingRatio = 0.88f, stiffness = 380f)) }
    }

    fun open() = settle(-2000f)
    fun close() = settle(2000f)
}

val LocalSheet = compositionLocalOf<SheetControl?> { null }

/** How far this page is from being the one on screen, in pages: 0 at rest, -1 one page to the right, +1 one to the left. Null off the pager. */
val LocalPageAway = staticCompositionLocalOf<(() -> Float)?> { null }

/**
 * For the pieces of a poster that come in with a swipe. Each piece is placed from the pager's own position, so it is as smooth
 * as the pager and the same piece on neighbouring pages is always the same distance apart. A piece moves with the page, a
 * little ahead of it ([lead] above 0: it arrives early and eases in) or a little behind it (below 0: it trails, then catches
 * up), so the pieces have slightly different curves. The title must not lead or trail: it is wider than the screen, and any
 * other curve would put two titles over each other. Off the pager it does nothing.
 */
@Composable
fun Modifier.pageSlide(order: Int): Modifier {
    val away = LocalPageAway.current ?: return this
    val lead = PageLeads.getOrElse(order) { 0f }
    return this.graphicsLayer {
        val a = away()
        val k = 1f + lead * (1f - kotlin.math.abs(a)).coerceAtLeast(0f)
        translationX = -a * k * size.width
        alpha = (1f - 0.7f * kotlin.math.abs(a)).coerceIn(0f, 1f)
    }
}

/** How far each piece leads (+) or trails (-) the page: title, widget, numbers, variant chips. */
private val PageLeads = listOf(0f, 0.30f, -0.22f, -0.36f)

/** For the pieces that stay where they are on every page (the top line): no slide, only a cross-fade as the page changes. */
@Composable
fun Modifier.pageHold(): Modifier {
    val away = LocalPageAway.current ?: return this
    return this.graphicsLayer { alpha = (1f - kotlin.math.abs(away())).coerceIn(0f, 1f) }
}

/** True while a screen is one page of the widget pager: the backdrop is drawn once behind all the pages, so a page paints none of its own. */
val LocalSharedBackdrop = compositionLocalOf { false }

/** Whether this page is the one on screen (the others only exist while a swipe is in flight). */
val LocalPageActive = compositionLocalOf { true }

/** Lets a page tell the pager its sheet is open, so a sideways drag inside the sheet does not turn the page. */
val LocalPagerGate = staticCompositionLocalOf<androidx.compose.runtime.MutableState<Boolean>?> { null }

/** The variants of the page on screen, for the panel that is pulled down over the poster; [pick] chooses one. */
class VariantSet(val kinds: List<WidgetKind>, val selected: Int, val pick: (Int) -> Unit)

/** The variants panel: 0 closed, 1 pulled all the way down. The poster slides down by [panelPx] to uncover it. */
class VariantsControl(private val anim: Animatable<Float, AnimationVector1D>, private val scope: CoroutineScope) {
    val fraction: Float get() = anim.value
    var panelPx by mutableFloatStateOf(1f)
    var set by mutableStateOf<VariantSet?>(null)
    val available: Boolean get() = (set?.kinds?.size ?: 0) > 1

    /** A drag of [dy] px (down is positive) moves the poster with the finger. */
    fun dragBy(dy: Float) {
        scope.launch { anim.snapTo((anim.value + dy / panelPx).coerceIn(0f, 1f)) }
    }

    fun settle(velocity: Float) {
        val target = when {
            velocity > 600f -> 1f
            velocity < -600f -> 0f
            else -> if (anim.value > 0.5f) 1f else 0f
        }
        scope.launch { anim.animateTo(target, spring(dampingRatio = 0.88f, stiffness = 380f)) }
    }

    fun close() = settle(-2000f)

    /** Opens the panel as a pull-down would, for the label that does the same. */
    fun open() = settle(2000f)
}

val LocalVariants = compositionLocalOf<VariantsControl?> { null }

/** What the poster's back arrow does. */
val LocalOnBack = staticCompositionLocalOf<() -> Unit> { {} }

@Composable
fun WSubFrame(
    onBack: () -> Unit,
    pinned: (@Composable () -> Unit)? = null,
    /** Screens with no widget to show start with the sheet already open; the poster is one pull down away. */
    startOpen: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalW.current
    var gesture by remember { mutableFloatStateOf(0f) }
    var fromRight by remember { mutableStateOf(false) }
    val g by animateFloatAsState(gesture, spring(stiffness = Spring.StiffnessHigh), label = "predictiveBack")

    val scope = rememberCoroutineScope()
    val anim = remember { Animatable(if (startOpen) 1f else 0f) }
    val control = remember { SheetControl(anim, scope) }
    val scroll = rememberScrollState()
    val sheetOpen by remember { derivedStateOf { anim.value > 0.5f } }

    val variants = LocalVariants.current
    val pageActive = LocalPageActive.current
    val gate = LocalPagerGate.current
    LaunchedEffect(pageActive, gate) {
        // only the page on screen speaks for the pager: while its sheet is open the pager does not take sideways drags
        androidx.compose.runtime.snapshotFlow { sheetOpen }.collect { if (pageActive) gate?.value = it }
    }
    PredictiveBackHandler { events ->
        try {
            events.collect { e ->
                // with the variants panel open, back closes it instead of leaving the screen
                if (variants == null || variants.fraction < 0.01f) {
                    gesture = e.progress
                    fromRight = e.swipeEdge == BackEventCompat.EDGE_RIGHT
                }
            }
            if (variants != null && variants.fraction > 0.01f) variants.close() else onBack()
        } catch (c: CancellationException) {
            gesture = 0f
            throw c
        }
    }
    // Registered after the one above, so while the sheet is open (and the poster is behind it) back closes the sheet first.
    PredictiveBackHandler(enabled = sheetOpen && !startOpen) { events ->
        try {
            events.collect { }
            control.close()
        } catch (c: CancellationException) {
            throw c
        }
    }

    // The sheet's list and the sheet's position share one finger: pulling up opens the sheet before the list scrolls,
    // and pulling down while the list is at its top closes the sheet.
    val connection = remember(control, scroll) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy < 0f && control.fraction < 1f) { control.dragBy(dy); return Offset(0f, dy) }
                if (dy > 0f && scroll.value == 0 && control.fraction > 0f) { control.dragBy(dy); return Offset(0f, dy) }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (control.fraction > 0.001f && control.fraction < 0.999f) { control.settle(available.y); return available }
                return Velocity.Zero
            }
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val s = 1f - 0.1f * g
                scaleX = s
                scaleY = s
                translationX = (if (fromRight) -1f else 1f) * g * 20.dp.toPx()
                shape = RoundedCornerShape((32f * g).dp)
                clip = true
            }
            .background(if (LocalSharedBackdrop.current) Color.Transparent else p.paper),
    ) {
        val screenPx = constraints.maxHeight.toFloat()
        SideEffect { control.screenPx = screenPx }
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val stage: @Composable () -> Unit = pinned ?: { PreviewStage(emptyList(), title = "") }

        CompositionLocalProvider(LocalSheet provides control, LocalOnBack provides onBack) {
            // the poster
            Box(Modifier.fillMaxSize()) { stage() }

            // the sheet
            Column(
                Modifier
                    .fillMaxWidth()
                    .layout { m, c ->
                        val h = (control.screenPx - control.dockPx).coerceAtLeast(0f).roundToInt()
                        val pl = m.measure(Constraints.fixed(c.maxWidth, h))
                        layout(c.maxWidth, h) { pl.place(0, 0) }
                    }
                    .graphicsLayer { translationY = lerp(control.screenPx, control.dockPx, anim.value) }
                    .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                    .background(p.paper)
                    .nestedScroll(connection),
            ) {
                // the grab handle: drag it, or tap it to close
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .draggable(
                            orientation = Orientation.Vertical,
                            state = rememberDraggableState { control.dragBy(it) },
                            onDragStopped = { control.settle(it) },
                        ),
                    contentAlignment = Alignment.Center,
                ) { Box(Modifier.size(width = 40.dp, height = 4.dp).clip(CircleShape).background(p.outline)) }

                Box(Modifier.weight(1f).fillMaxWidth().fadeEdges(top = 24.dp, topAmount = { scroll.value / 36f })) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        content()
                        Spacer(Modifier.height(bottom + 40.dp))
                    }
                }
            }
        }
    }
}

/**
 * One line of heavy display text that always fits: the font's width axis is narrowed step by step until it does.
 * The size never changes, so the same kind of text is the same size everywhere.
 */
@Composable
fun FitWidthText(text: String, size: Int, color: Color, modifier: Modifier = Modifier, spacing: Float = -0.4f) {
    val c = LocalContext.current
    val measurer = rememberTextMeasurer()
    val base = wDisplay(size, color, wdth = 125f, spacing = spacing)
    BoxWithConstraints(modifier) {
        val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val steps = listOf(125f, 114f, 104f, 94f, 84f, 75f)
        val fit = remember(text, size, maxW) {
            steps.firstOrNull { w ->
                measurer.measure(AnnotatedString(text), style = base.copy(fontFamily = WFonts.display(c, w)), softWrap = false).size.width <= maxW
            }
        } ?: steps.last()
        Text(text, style = base.copy(fontFamily = WFonts.display(c, fit)), softWrap = false, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Where a long title breaks. Set by hand where the automatic middle would cut it badly. */
internal val TitleBreaks = mapOf("PANCHANG" to 3, "WIKIPEDIA" to 4, "COMPLICATIONS" to 6, "WIDGETS" to 3, "COUNTDOWN" to 5)

/**
 * The big screen title, 72sp on every screen. A long word is broken across two lines mid-word, like a poster,
 * and each line is fitted to the width by the width axis.
 */
@Composable
fun WTitle(text: String) {
    val t = text.uppercase()
    val at = TitleBreaks[t] ?: if (t.length >= 7 && ' ' !in t) (t.length + 1) / 2 else null
    val ink = LocalW.current.ink
    Column(Modifier.fillMaxWidth()) {
        if (at == null) FitWidthText(t, 72, ink, Modifier.fillMaxWidth(), spacing = -2f)
        else {
            FitWidthText(t.take(at), 72, ink, Modifier.fillMaxWidth(), spacing = -2f)
            FitWidthText(t.drop(at), 72, ink, Modifier.fillMaxWidth().offset(y = (-6).dp), spacing = -2f)
        }
    }
}

/** One readout of a specimen row: a big numeral, an optional superscript unit, a tiny caption. */
class SpecItem(val value: String, val caption: String, val unit: String? = null)

/**
 * The key numbers of a screen, set like a specimen sheet: a heavy rule, a huge numeral with its unit raised beside it,
 * a tiny caption underneath. The numeral is fitted with the width axis, so every one stays the same size.
 */
@Composable
fun WSpec(vararg items: SpecItem) {
    val p = LocalW.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        items.forEach { item ->
            Column(Modifier.weight(1f)) {
                Box(Modifier.fillMaxWidth().height(2.dp).background(p.ink))
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.Top) {
                    FitWidthText(item.value, 52, p.ink, Modifier.weight(1f, fill = false), spacing = -2f)
                    if (item.unit != null) Text(item.unit, style = wMono(12, p.ink, FontWeight.Bold, 0f), modifier = Modifier.padding(start = 3.dp, top = 8.dp))
                }
                Text(item.caption.uppercase(), style = wMono(10, p.soft, FontWeight.Medium, 1.4f))
            }
        }
    }
}

/** A line of mono caps under a title. */
@Composable
fun WCaption(text: String, modifier: Modifier = Modifier) {
    Text(text, style = wBody(14, 500, LocalW.current.soft), modifier = modifier.padding(start = 2.dp, bottom = 4.dp))
}

/**
 * The fill of a pill or plate. Flow fills it; Brick draws the same shape as an outline on the paper, which is the
 * whole difference between the two themes.
 */
@Composable
fun Modifier.wSurface(shape: Shape, fill: Color = LocalW.current.surface): Modifier {
    val p = LocalW.current
    return this.clip(shape).background(fill).then(if (p.brick) Modifier.border(1.5.dp, p.ink, shape) else Modifier)
}

/** Diagonal hatching, clipped to whatever it is drawn behind: the mark for "off" and "needs access". */
fun Modifier.hatch(color: Color, gap: Float = 9f): Modifier = this.drawBehind {
    val g = gap * density
    var x = -size.height
    while (x < size.width) {
        drawLine(color, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 1.6f * density)
        x += g
    }
}

// ==========================================================
// SWITCH
// The knob is the O of ON and OFF: a pill with a knob, then the rest of the word. On, the knob is solid and sits at the
// right, so it closes the O of "ON". Off, it is a ring at the left and the "FF" is outlined.
// ==========================================================
@Composable
fun WSwitch(checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalW.current
    val view = LocalView.current
    val x by animateDpAsState(if (checked) 22.dp else 0.dp, WMotion.fastSpatial(), label = "knob")
    val fill by animateColorAsState(if (checked) p.acid else Color.Transparent, label = "knobFill")
    Row(
        modifier.clickable { view.tick(); onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            Modifier.size(width = 52.dp, height = 30.dp).clip(CircleShape).border(2.dp, p.ink, CircleShape).padding(3.dp),
        ) {
            Box(Modifier.align(Alignment.CenterStart).offset(x = x).size(22.dp).clip(CircleShape).background(fill).border(2.dp, p.ink, CircleShape))
        }
        val word = wDisplay(22, p.ink, wdth = 118f, spacing = 0f)
        Box(Modifier.width(34.dp)) {
            if (checked) Text("N", style = word, maxLines = 1, softWrap = false)
            else Text("FF", style = word.copy(drawStyle = Stroke(width = 2.5f)), maxLines = 1, softWrap = false)
        }
    }
}

// ==========================================================
// BLOCKS AND ROWS
// ==========================================================

/** One row inside a block. `checked == null` means the row is a plain action (or just information). */
class WItem(
    val title: String,
    val sub: String? = null,
    val checked: Boolean? = null,
    val onChange: (Boolean) -> Unit = {},
    val onClick: (() -> Unit)? = null,
    /** Shown in the accent at the end of an action row instead of the chevron. */
    val value: String? = null,
    val valueMuted: Boolean = false,
)

/** A labelled stack of rows that interlock like a button group. */
@Composable
fun WBlock(label: String, items: List<WItem>) {
    WLabel(label, count = items.size)
    Column(Modifier.animateContentSizeIfMotion(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        items.forEachIndexed { i, item -> WRow(item, groupCorners(i, items.size)) }
    }
}

@Composable
private fun Modifier.animateContentSizeIfMotion(): Modifier = if (WMotion.enabled) this.animateContentSize(WMotion.spatial()) else this

@Composable
fun WRow(item: WItem, corners: List<Dp>) {
    val p = LocalW.current
    val view = LocalView.current
    val interactive = item.checked != null || item.onClick != null
    val source = remember { MutableInteractionSource() }
    val onP by animateFloatAsState(if (item.checked == true) 1f else 0f, WMotion.spatial(), label = "rowOn")
    val shape = PressCornerShape(corners[0], corners[1], corners[2], corners[3], maxOf(if (interactive) pressMorph(source) else 0f, onP * 0.55f), to = 22.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .wSurface(shape)
            .then(
                if (interactive) Modifier.clickable(interactionSource = source, indication = null) {
                    if (item.checked != null) item.onChange(!item.checked) else { view.tick(); item.onClick?.invoke() }
                } else Modifier,
            )
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 14.dp)) {
            Text(item.title, style = wBody(17, 700))
            if (item.sub != null) Text(item.sub, style = wBody(13, 500, p.soft, 18))
        }
        when {
            item.checked != null -> WSwitch(item.checked, item.onChange)
            item.onClick != null && item.value != null -> Text(
                item.value.uppercase(),
                style = wMono(13, if (item.valueMuted) p.soft else p.acidText, FontWeight.Bold, 1.2f),
            )
            item.onClick != null -> Text("→", style = wMono(18, p.ink, FontWeight.Bold, 0f))
        }
    }
}

/** A plate for anything that is not a row: chips, fields, a sentence. */
@Composable
fun WPlate(label: String? = null, hint: String? = null, count: Int? = null, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalW.current
    if (label != null) WLabel(label, count = count)
    Column(
        Modifier.fillMaxWidth().wSurface(RoundedCornerShape(22.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (hint != null) Text(hint, style = wBody(13, 500, p.soft, 18))
        content()
    }
}

/**
 * One feature with its own switch and, while it is on, its settings underneath. Off, it is only the header, so a long
 * list of features stays short. [on] == null makes a card that is always open and has no switch.
 */
@Composable
fun WCard(
    title: String, sub: String?, on: Boolean?, onToggle: (Boolean) -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalW.current
    val view = LocalView.current
    Column(
        Modifier.fillMaxWidth().wSurface(RoundedCornerShape(22.dp)).animateContentSizeIfMotion(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (on != null) Modifier.clickable { view.tick(); onToggle(!on) } else Modifier)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 14.dp)) {
                Text(title, style = wBody(17, 700))
                if (sub != null) Text(sub, style = wBody(13, 500, p.soft, 18))
            }
            if (on != null) WSwitch(on, onToggle)
        }
        if (on != false) {
            Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.outline))
                content()
            }
        }
    }
}

/** One setting inside a [WCard]: a mono caps label, the control, and an optional line of explanation. */
@Composable
fun WSetting(label: String, hint: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalW.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label.uppercase(), style = wMono(10, p.soft, FontWeight.Bold, 1.4f))
        content()
        if (hint != null) Text(hint, style = wBody(12, 500, p.soft, 16))
    }
}

/** One option of a small set: pill outline when off, filled accent when picked. */
@Composable
fun WChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalW.current
    val view = LocalView.current
    val fill by animateColorAsState(if (selected) p.acid else Color.Transparent, label = "chipFill")
    Box(
        Modifier
            .clip(CircleShape)
            .background(fill)
            .border(if (selected) 0.dp else 1.5.dp, p.line, CircleShape)
            .clickable { view.tick(); onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(text, style = wBody(14, 700, if (selected) p.onAcid else p.ink))
    }
}

/** Single choice from a list of long labels: stacked rows that interlock, the picked one ringed in the accent with a tick. */
@Composable
fun WPick(options: List<String>, selected: Int, onPick: (Int) -> Unit) {
    val p = LocalW.current
    val view = LocalView.current
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        options.forEachIndexed { i, text ->
            val on = i == selected
            val corners = groupCorners(i, options.size)
            val source = remember { MutableInteractionSource() }
            val press = pressMorph(source)
            // the picked row opens to a full pill and the one it replaces springs back to its place in the stack
            val pill by animateFloatAsState(
                targetValue = if (on) 1f else 0f,
                animationSpec = if (WMotion.enabled) spring(dampingRatio = 0.6f, stiffness = 420f) else snap(),
                label = "pickPill",
            )
            // pressed or picked: the inner corners round out to the radius of the outer four, not to a full pill
            val shape = PressCornerShape(corners[0], corners[1], corners[2], corners[3], maxOf(press, pill), to = 22.dp)
            val ring by animateColorAsState(if (on) p.acid else Color.Transparent, label = "pickRing")
            Row(
                Modifier.fillMaxWidth().clip(shape).background(p.paper).border(1.5.dp, ring, shape)
                    .clickable(interactionSource = source, indication = null) { view.tick(); onPick(i) }
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text, style = wBody(15, if (on) 700 else 600), modifier = Modifier.weight(1f).padding(end = 12.dp))
                Box(
                    Modifier.size(22.dp).clip(CircleShape).background(if (on) p.acid else Color.Transparent)
                        .border(if (on) 0.dp else 1.5.dp, p.line, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (pill > 0.02f) Canvas(Modifier.size(12.dp).graphicsLayer { scaleX = pill.coerceAtLeast(0f); scaleY = pill.coerceAtLeast(0f) }) {
                        val w = size.width
                        drawLine(p.onAcid, Offset(w * 0.10f, w * 0.55f), Offset(w * 0.40f, w * 0.85f), strokeWidth = 3.5f, cap = StrokeCap.Round)
                        drawLine(p.onAcid, Offset(w * 0.40f, w * 0.85f), Offset(w * 0.92f, w * 0.18f), strokeWidth = 3.5f, cap = StrokeCap.Round)
                    }
                }
            }
        }
    }
}

/**
 * Single choice from a list of short labels: a connected button group (Material 3 Expressive toggle buttons, the picked one
 * morphing to a full pill). If the labels would not fit in one row, the options are the vertical list of [WPick] instead.
 */
@Composable
fun WChips(options: List<String>, selected: Int, onPick: (Int) -> Unit) {
    val p = LocalW.current
    val view = LocalView.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelStyle = wBody(14, 700)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val padding = 16f
        val need = options.sumOf { measurer.measure(it, labelStyle, maxLines = 1).size.width.toDouble() }.toFloat() / density.density +
            options.size * 2 * padding + (options.size - 1) * 2f
        if (need <= maxWidth.value) {
            Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                options.forEachIndexed { i, o ->
                    val on = i == selected
                    ToggleButton(
                        checked = on,
                        onCheckedChange = { view.tick(); onPick(i) },
                        modifier = Modifier.height(48.dp).semantics { role = Role.RadioButton },
                        shapes = when (i) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        colors = ToggleButtonDefaults.colors(
                            containerColor = p.paper, contentColor = p.ink,
                            checkedContainerColor = p.acid, checkedContentColor = p.onAcid,
                        ),
                        contentPadding = PaddingValues(horizontal = padding.dp),
                    ) { Text(o, style = wBody(14, 700, if (on) p.onAcid else p.ink), maxLines = 1) }
                }
            }
        } else WPick(options, selected, onPick)
    }
}

/** A text field on a paper inset, with a mono label. */
@Composable
fun WField(label: String, value: String, onValue: (String) -> Unit, modifier: Modifier = Modifier, keyboard: KeyboardType = KeyboardType.Text, error: Boolean = false) {
    val p = LocalW.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label.uppercase(), style = wMono(10, if (error) Color(0xFFFF4A2B) else p.soft, FontWeight.Bold, 1.3f))
        val shape = RoundedCornerShape(14.dp)
        BasicTextField(
            value = value,
            onValueChange = onValue,
            singleLine = true,
            textStyle = wBody(16, 600),
            cursorBrush = SolidColor(p.acidText),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().clip(shape).background(p.paper)
                        .border(if (error) 2.dp else if (p.brick) 1.5.dp else 1.dp, if (error) Color(0xFFFF4A2B) else p.line, shape)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) { inner() }
            },
        )
    }
}

/** A pill button. Filled is the main action; outlined is everything else. */
@Composable
fun WButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = true) {
    val p = LocalW.current
    val view = LocalView.current
    val shape = CircleShape
    Box(
        modifier
            .height(48.dp)
            .clip(shape)
            .background(if (filled) p.acid else Color.Transparent)
            .border(if (filled) 0.dp else 1.5.dp, p.line, shape)
            .clickable { view.tick(); onClick() }
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label.uppercase(), style = wMono(13, if (filled) p.onAcid else p.ink, FontWeight.Bold, 1.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ==========================================================
// HOME TILE
// A widget's tile: a header with a Material 3 Expressive shape badge (it morphs into a second shape while the tile is
// pressed) holding the widget's icon and a mono caption, the widget itself live, and its name fitted to the width.
// Tiles without a widget (Access, Look, Widgets) put a bigger badge on top instead. The loud tile is filled with the
// accent. onClick hands back the tile's centre, so the screen it opens can grow out of it.
// ==========================================================
@Composable
private fun TileBadge(icon: ImageVector, morph: Morph, t: Float, box: Dp, glyph: Dp, bg: Color, fg: Color) {
    Box(Modifier.size(box).clip(MorphShape(morph, t)).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(glyph))
    }
}

@Composable
fun WTile(
    modifier: Modifier,
    icon: ImageVector,
    title: String,
    caption: String,
    from: RoundedPolygon,
    to: RoundedPolygon,
    loud: Boolean = false,
    preview: WidgetKind? = null,
    onClick: (Offset) -> Unit,
) {
    val p = LocalW.current
    val view = LocalView.current
    val source = remember { MutableInteractionSource() }
    val t = pressMorph(source)
    val morph = remember(from, to) { Morph(from, to) }
    val fill = if (loud) p.acid else p.surface
    val ink = if (loud) p.onAcid else p.ink
    val sub = if (loud) p.onAcid.copy(alpha = 0.7f) else p.soft
    val badgeBg = if (loud) p.onAcid else p.acid
    val badgeFg = if (loud) p.acid else p.onAcid
    var center by remember { mutableStateOf(Offset.Zero) }
    Column(
        modifier
            .onGloballyPositioned { center = it.boundsInRoot().center }
            .clip(PressCornerShape(30.dp, 30.dp, 30.dp, 30.dp, t))
            .background(fill)
            .clickable(interactionSource = source, indication = null) { view.tick(); onClick(center) }
            .padding(14.dp),
    ) {
        if (preview != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TileBadge(icon, morph, t, 30.dp, 16.dp, badgeBg, badgeFg)
                Text(
                    caption.uppercase(), style = wMono(10, sub, FontWeight.Medium, 1.1f), maxLines = 1,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            WidgetImage(preview, Modifier.weight(1f).fillMaxWidth(), radius = 18.dp)
            Spacer(Modifier.height(10.dp))
            FitWidthText(title.uppercase(), 20, ink, Modifier.fillMaxWidth())
        } else {
            TileBadge(icon, morph, t, 46.dp, 24.dp, badgeBg, badgeFg)
            Spacer(Modifier.weight(1f))
            FitWidthText(title.uppercase(), 20, ink, Modifier.fillMaxWidth())
            Spacer(Modifier.height(4.dp))
            Text(caption.uppercase(), style = wMono(10, sub, FontWeight.Medium, 1.1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
