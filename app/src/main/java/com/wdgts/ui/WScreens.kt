package com.wdgts.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight as PagerFontWeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ExposedDropdownMenu
import androidx.core.app.NotificationManagerCompat
import androidx.health.connect.client.PermissionController
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.wdgts.core.Prefs
import com.wdgts.f1.F1Widget
import com.wdgts.hud.Aqi
import com.wdgts.hud.HudBluetooth
import com.wdgts.hud.HudComposer
import com.wdgts.widgets.BREATHE_PATTERNS
import com.wdgts.widgets.BreatheWidget
import com.wdgts.hud.HudFootball
import com.wdgts.hud.HudHealth
import com.wdgts.hud.HudMock
import com.wdgts.hud.HudNative
import com.wdgts.hud.HudRemoteWidget
import com.wdgts.hud.HudTools
import com.wdgts.hud.HudNativePrefs
import com.wdgts.hud.HudPrefs
import com.wdgts.hud.HudSources
import com.wdgts.hud.HudWidget
import com.wdgts.hud.engine.HudPlan
import com.wdgts.hud.engine.HudShapes
import com.wdgts.hud.engine.smartspacer.HudSmartspacerSource
import com.wdgts.hud.engine.smartspacer.HudSmartspacerSource.Access
import com.wdgts.music.MusicPrefs
import com.wdgts.music.MusicState
import com.wdgts.music.MusicWidgets
import com.wdgts.sports.MonoCrest
import com.wdgts.sports.TeamWidget
import com.wdgts.widgets.CountdownBrutalWidget
import com.wdgts.widgets.CountdownShapeWidget
import com.wdgts.widgets.KanjiWidget
import com.wdgts.widgets.STREAKS
import com.wdgts.widgets.StreakDef
import com.wdgts.widgets.Streaks
import com.wdgts.widgets.StreaksWidget
import com.wdgts.widgets.AppResolver
import com.wdgts.widgets.MAX_STREAKS
import com.wdgts.widgets.TithiWidget
import com.wdgts.widgets.refreshEverything
import com.wdgts.widgets.refreshKanjiWidgets
import com.wdgts.wiki.WikiWidget
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen { Home, Hud, ChipApps, HudComplications, HudTest, HudRemote, HudRank, Breathe, Panchang, Streaks, Countdown, Sports, Music, Study, Wiki, Gallery, Connections, Look }

/** First run shows the intro; after that, the home screen and the screens behind it. [ssTick] bumps when Smartspacer's permission dialog returns. */
@Composable
fun WdgtsApp(ssTick: Int) {
    val c = LocalContext.current
    Crossfade(targetState = UiPrefs.onboarded, animationSpec = WMotion.effects(), label = "root") { done ->
        if (!done) WOnboarding(ssTick) { UiPrefs.setOnboarded(c, true) } else Navigator(ssTick)
    }
}

/** Which screen is open. A screen grows out of the tile that was tapped and shrinks back into it. */
@Composable
private fun Navigator(ssTick: Int) {
    val view = LocalView.current
    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
    var origin by remember { mutableStateOf(TransformOrigin.Center) }
    val open = { s: Screen, at: Offset ->
        origin = TransformOrigin(at.x / view.width.coerceAtLeast(1), at.y / view.height.coerceAtLeast(1))
        screen = s
    }
    // the widget screens are the pages of one pager: paging between them is not a screen change, so only the page moves
    val key = if (screen in PagerScreens) Screen.Hud else screen
    AnimatedContent(
        targetState = key,
        transitionSpec = {
            val toHome = targetState == Screen.Home
            (fadeIn(WMotion.effects()) + scaleIn(WMotion.spatial(), initialScale = if (toHome) 1.04f else 0.86f, transformOrigin = origin)) togetherWith
                (fadeOut(WMotion.fastEffects()) + scaleOut(WMotion.spatial(), targetScale = if (toHome) 0.86f else 1.04f, transformOrigin = origin))
        },
        label = "screen",
    ) { s ->
        val home = { screen = Screen.Home }
        val go = { to: Screen -> screen = to }
        when (s) {
            Screen.Home -> WHome(open)
            Screen.Hud -> WidgetPager(screen, { screen = it }, home, go)
            Screen.ChipApps -> ChipAppsScreen { screen = Screen.Hud }
            Screen.HudComplications -> HudComplicationsScreen({ screen = Screen.Hud }, { screen = it })
            Screen.HudTest -> HudTestScreen { screen = Screen.Hud }
            Screen.HudRemote -> HudRemoteScreen { screen = Screen.Hud }
            Screen.HudRank -> HudRankScreen(home)
            Screen.Gallery -> GalleryScreen(home)
            Screen.Connections -> ConnectionsScreen(ssTick, home)
            Screen.Look -> LookScreen(home)
            // the rest are pages of the pager and never the key
            else -> Unit
        }
    }
}

/** The widget screens, in the order the pager swipes through them: round the colour wheel, so a swipe is never a jump in colour. */
private val PagerScreens = listOf(Screen.Sports, Screen.Breathe, Screen.Panchang, Screen.Wiki, Screen.Hud, Screen.Countdown, Screen.Music, Screen.Study, Screen.Streaks)

/** The title each page passes to its poster; its hue is looked up by it. */
private val PagerTitles = listOf("Sports", "Breathe", "Panchang", "Wikipedia", "HUD", "Countdown", "Music", "Study", "Streaks")

/** How tall the variants panel is under the status bar (dp): its label row and the carousel. */
private const val VARIANTS_PANEL_DP = 258

/** The hue [f] of the way from [a] to [b], going the short way round the wheel. */
private fun lerpHue(a: Float, b: Float, f: Float): Float {
    val d = ((b - a) % 360f + 540f) % 360f - 180f
    return ((a + d * f) % 360f + 360f) % 360f
}

/**
 * Left and right page through the widgets. The backdrop is drawn once behind the pages and its hue follows the swipe, so the
 * colours flow while each page's contents slide (and thin out as they leave). Pulling down on a poster slides the whole
 * screen down, as a card with rounded top corners, over a black panel that holds the page's variants.
 */
@Composable
private fun WidgetPager(current: Screen, onPage: (Screen) -> Unit, home: () -> Unit, go: (Screen) -> Unit) {
    val p = LocalW.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(initialPage = PagerScreens.indexOf(current).coerceAtLeast(0)) { PagerScreens.size }
    // a page turned: that is now the open screen (so it is what back, and a restart, remember)
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { onPage(PagerScreens[it]) } }
    // a screen opened another widget screen (a link inside a page): turn to it
    LaunchedEffect(current) {
        val i = PagerScreens.indexOf(current)
        if (i >= 0 && i != pager.targetPage) pager.animateScrollToPage(i)
    }
    val gate = remember { androidx.compose.runtime.mutableStateOf(false) }
    val vAnim = remember { Animatable(0f) }
    val vc = remember { VariantsControl(vAnim, scope) }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // the panel is as tall as the tallest variant it holds, plus its label row and the name under each
    val tallest by remember { androidx.compose.runtime.derivedStateOf { vc.set?.kinds?.maxOfOrNull { it.hDp } ?: 156 } }
    val panelDp = statusTop + (tallest + 96).dp
    SideEffect { vc.panelPx = with(density) { panelDp.toPx() } }

    val pos = pager.currentPage + pager.currentPageOffsetFraction
    val i0 = kotlin.math.floor(pos).toInt().coerceIn(0, PagerScreens.lastIndex)
    val i1 = (i0 + 1).coerceAtMost(PagerScreens.lastIndex)
    val hue = lerpHue(hueFor(PagerTitles[i0]), hueFor(PagerTitles[i1]), (pos - i0).coerceIn(0f, 1f))

    // read through derived state, so the pages are not recomposed on every frame of a pull
    val panelShown by remember { androidx.compose.runtime.derivedStateOf { vAnim.value > 0.001f } }
    val pagerLocked by remember { androidx.compose.runtime.derivedStateOf { gate.value || vAnim.value >= 0.01f } }

    // The black panel is under the status bar: its icons go light while the panel is down, and back to the app's own after.
    val view = LocalView.current
    LaunchedEffect(view, p.dark) {
        val window = (view.context as? android.app.Activity)?.window ?: return@LaunchedEffect
        val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
        snapshotFlow { vAnim.value > 0.25f }.collect { down -> controller.isAppearanceLightStatusBars = if (down) false else !p.dark }
    }
    androidx.compose.runtime.DisposableEffect(view, p.dark) {
        onDispose {
            val window = (view.context as? android.app.Activity)?.window
            if (window != null) androidx.core.view.WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !p.dark
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (panelShown) VariantsPanel(vc, Modifier.height(panelDp))
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val v = vAnim.value
                    translationY = vc.panelPx * v
                    // the spring settles a little past 0 on the way up: a negative corner is a crash, so never below 0
                    val r = (32f * v).coerceAtLeast(0f)
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = r.dp, topEnd = r.dp)
                    clip = true
                }
                .posterBackdrop(hue, p.dark),
        ) {
            CompositionLocalProvider(LocalSharedBackdrop provides true, LocalPagerGate provides gate, LocalVariants provides vc) {
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.fillMaxSize(),
                    // a page lands with a little bounce
                    flingBehavior = androidx.compose.foundation.pager.PagerDefaults.flingBehavior(
                        state = pager,
                        snapAnimationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = 420f),
                    ),
                    beyondViewportPageCount = 0,
                    // not while the sheet is open (the sheet's own drags), nor while the variants panel is down
                    userScrollEnabled = !pagerLocked,
                ) { page ->
                    // how far this page is from the one on screen; read lazily, so a swipe does not recompose anything
                    val away = { (pager.currentPage - page) + pager.currentPageOffsetFraction }
                    CompositionLocalProvider(LocalPageActive provides (page == pager.currentPage), LocalPageAway provides away) {
                        // the pager slides the page; this holds it still, so each piece can come in on its own spring
                        Box(Modifier.fillMaxSize().graphicsLayer { translationX = away() * size.width }) {
                            when (PagerScreens[page]) {
                                Screen.Hud -> HudScreen(home, go)
                                Screen.Breathe -> BreatheScreen(home)
                                Screen.Panchang -> PanchangScreen(home)
                                Screen.Streaks -> StreaksScreen(home)
                                Screen.Countdown -> CountdownScreen(home)
                                Screen.Sports -> SportsScreen(home)
                                Screen.Music -> MusicScreen(home, go)
                                Screen.Study -> StudyScreen(home)
                                Screen.Wiki -> WikiScreen(home)
                                else -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The black panel behind the poster: the page's variants as always-on-display wireframes in a carousel of our own. The one in
 * focus is full size; its neighbours are narrower, and every item keeps the same corner radius until it is narrower than two
 * radii, when it is a full pill. The row sits inside a 20dp padding on both sides, so nothing runs off the screen edge.
 * Swipe to bring one into focus, tap the one in focus to use it.
 */
@Composable
private fun VariantsPanel(vc: VariantsControl, modifier: Modifier) {
    val set = vc.set
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    androidx.compose.foundation.layout.Column(modifier.fillMaxWidth().padding(top = top)) {
        Text(
            "VARIANTS · ${set?.kinds?.size ?: 0}", style = wMono(11, Color(0xFFF2F2EE), PagerFontWeight.Bold, 1.4f),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
        )
        if (set != null) CarouselRow(set, vc)
    }
}

/** A rounded rectangle whose corner radius is [radius] until the width is under two radii, then a pill: it follows the size it is clipped to. */
private class PillShape(private val radius: Float) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density): androidx.compose.ui.graphics.Outline {
        val r = minOf(radius, size.width / 2f, size.height / 2f)
        return androidx.compose.ui.graphics.Outline.Rounded(
            androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, androidx.compose.ui.geometry.CornerRadius(r, r)),
        )
    }
}

@Composable
private fun CarouselRow(set: VariantSet, vc: VariantsControl) {
    val density = LocalDensity.current
    val gapDp = 8f
    val padDp = 20f
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val rowW = maxWidth.value          // read here: the nested Box below hides this scope's maxWidth
        val inner = rowW - 2 * padDp
        val maxW = set.kinds.maxOf { it.wDp }.toFloat()
        val maxH = set.kinds.maxOf { it.hDp }.toFloat()
        // the focused item is at most about 60% of the row, so a neighbour on each side always fits inside the padding
        val k = minOf(1f, inner * 0.6f / maxW)
        val fullW = maxW * k
        val fullH = maxH * k
        val narrow = ((inner - fullW - 2 * gapDp) / 2f).coerceIn(30f, 64f)
        val s1 = (fullW + narrow) / 2f + gapDp                      // from the centre of the one in focus to the centre of the next
        val radius = 26f * k
        val pager = androidx.compose.foundation.pager.rememberPagerState(initialPage = set.selected.coerceIn(0, set.kinds.lastIndex)) { set.kinds.size }
        val scope = rememberCoroutineScope()
        val focus by remember { androidx.compose.runtime.derivedStateOf { pager.currentPage } }
        androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(fullH.dp).padding(horizontal = padDp.dp)) {
                // the items, laid out from the pager's position: neighbours hug the one in focus with a constant gap
                androidx.compose.ui.layout.Layout(
                    content = {
                        set.kinds.forEachIndexed { i, kind ->
                            var hasCard by remember(kind.id) { androidx.compose.runtime.mutableStateOf(false) }
                            val shape = remember { PillShape(with(density) { radius.dp.toPx() }) }
                            Box(
                                Modifier
                                    .clip(shape)
                                    .then(if (hasCard) Modifier.border(1.4.dp, Color.White, shape) else Modifier),
                                contentAlignment = Alignment.Center,
                            ) {
                                // laid out at its full size and centred: a narrower item shows the middle of it, cut by its outline
                                WidgetImage(
                                    kind, Modifier.requiredSize(fullW.dp, fullH.dp), radius = 0.dp, aod = true,
                                    onCard = { hasCard = it },
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                ) { measurables, constraints ->
                    val pos = pager.currentPage + pager.currentPageOffsetFraction
                    val centre = constraints.maxWidth / 2f
                    val place = measurables.mapIndexed { i, m ->
                        val d = i - pos
                        val ad = kotlin.math.abs(d)
                        val width = when {
                            ad <= 1f -> fullW + (narrow - fullW) * ad
                            else -> narrow * (2f - ad).coerceIn(0f, 1f)       // beyond the first neighbour it narrows away, not off the screen
                        }
                        val offset = when {
                            ad <= 1f -> ad * s1
                            else -> s1 + (ad - 1f) * (narrow + gapDp)
                        } * (if (d < 0) -1f else 1f)
                        val wPx = (width * density.density).toInt().coerceAtLeast(0)
                        val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(wPx, (fullH * density.density).toInt()))
                        Triple(p, centre + offset * density.density - wPx / 2f, wPx)
                    }
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        place.forEach { (p, x, wPx) -> if (wPx > 0) p.place(x.toInt(), 0) }
                    }
                }
                // the gestures and the taps: the pager's pages are invisible, one drag of a page is one step along the row
                androidx.compose.foundation.pager.HorizontalPager(
                    state = pager,
                    modifier = Modifier.fillMaxSize(),
                    pageSize = androidx.compose.foundation.pager.PageSize.Fixed(s1.dp),
                    contentPadding = PaddingValues(horizontal = ((rowW - 2 * padDp - s1) / 2f).coerceAtLeast(0f).dp),
                    flingBehavior = androidx.compose.foundation.pager.PagerDefaults.flingBehavior(
                        state = pager,
                        snapAnimationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 420f),
                    ),
                    beyondViewportPageCount = 1,
                ) { page ->
                    Box(
                        Modifier.fillMaxSize().clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null,
                        ) {
                            if (page == pager.currentPage) { set.pick(page); vc.close() } else scope.launch { pager.animateScrollToPage(page) }
                        },
                    )
                }
            }
            // the name and size of the one in focus
            val kind = set.kinds[focus.coerceIn(0, set.kinds.lastIndex)]
            Row(
                Modifier.fillMaxWidth().padding(horizontal = (padDp + 4).dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(kind.short, style = wMono(10, Color(0xFFF2F2EE), PagerFontWeight.Bold, 1.2f), maxLines = 1)
                Text(
                    if (focus == set.selected) "● ${kind.size}" else kind.size,
                    style = wMono(10, if (focus == set.selected) Color(0xFFF2F2EE) else Color(0xFF8E9396), PagerFontWeight.Bold, 1.2f), maxLines = 1,
                )
            }
        }
    }
}

private fun copy(c: Context, label: String, text: String) {
    c.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(c, "Copied ${text.length} characters", Toast.LENGTH_SHORT).show()
}

// ==========================================================
// HUD
// ==========================================================
@Composable
private fun HudScreen(onBack: () -> Unit, go: (Screen) -> Unit) {
    val c = LocalContext.current
    fun refresh() { HudWidget().refreshAll(c.applicationContext); Preview.bump() }
    var badge by remember { mutableIntStateOf(HudPrefs.badgeMode(c)) }
    var badgeShape by remember { mutableIntStateOf(HudPrefs.badgeShape(c)) }
    var bySun by remember { mutableStateOf(HudPrefs.dayNightBySun(c)) }
    var fill by remember { mutableStateOf(HudPrefs.fill(c)) }
    var you by remember { mutableStateOf(HudPrefs.materialYou(c)) }
    var ink by remember { mutableIntStateOf(HudPrefs.ink(c)) }
    var source by remember { mutableIntStateOf(HudPrefs.source(c)) }
    var edge by remember { mutableIntStateOf(HudPrefs.edge(c)) }
    var bounds by remember { mutableStateOf(HudPrefs.showBounds(c)) }

    WSubFrame(onBack, pinned = { PreviewStage(listOf(Kinds.Hud), title = "HUD") }) {
        WCaption("The date line, then up to three lines (a 4x1 shows two)")

        WLabel("Content")
        WCard(
            "Data source",
            "Smartspacer costs some battery. Without it the HUD loses only what Smartspacer reads from other widgets (At a Glance, Google Home).",
            on = null,
        ) {
            WPick(listOf("Smartspacer and the app's own sources", "The app's own sources only", "Smartspacer only"), source) {
                source = it; HudPrefs.setSource(c, it)
                if (HudPrefs.usesSmartspacer(c)) HudSmartspacerSource.start(c.applicationContext) { HudWidget().refreshAll(c.applicationContext) }
                else HudSmartspacerSource.stop()
                refresh()
            }
        }
        WBlock(
            "What it shows",
            listOf(
                WItem("Complications", "Sunrise and sunset, birthdays, bedtime, steps, air quality, rain, events, football: when each one shows.", onClick = { go(Screen.HudComplications) }),
                WItem("Live ranking", "Every block the HUD is weighing right now, and why each one made it or didn't.", onClick = { go(Screen.HudRank) }),
                WItem("Try them with sample data", "See any complication on the HUD without waiting for it.", onClick = { go(Screen.HudTest) }),
                WItem("Remote buttons", "The HUD remote widget: which buttons it shows and how big.", onClick = { go(Screen.HudRemote) }),
            ),
        )

        WLabel("Layout")
        WCard("Edge padding", "The air between the text and the widget's edge. Auto goes tight where the launcher already pads the widget (2 rows or taller).", on = null) {
            WPick(listOf("Tight", "Normal", "Roomy", "Auto"), edge) { edge = it; HudPrefs.setEdge(c, it); refresh() }
        }
        WCard("Date line", "Between the month and the time. The Nothing clock puts a time-zone burst there.", on = null) {
            WPick(listOf("Nothing", "Sun or moon (day / night)", "Time zone, always", "Time zone, only away from home"), badge) {
                badge = it; HudPrefs.setBadgeMode(c, it); refresh()
            }
            WSetting("Day and night", "Switch the sun and moon glyph at sunrise and sunset instead of 06:00 and 18:00.") {
                WChips(listOf("At 06:00 and 18:00", "At sunrise and sunset"), if (bySun) 1 else 0) { bySun = it == 1; HudPrefs.setDayNightBySun(c, bySun); refresh() }
            }
            WSetting("Badge shape", "The time-zone badge: the Nothing burst, a clover, or a Material shape.") {
                WChips(listOf("Burst", "Clover") + HudShapes.badgeNames, badgeShape) { badgeShape = it; HudPrefs.setBadgeShape(c, it); refresh() }
            }
        }
        WBlock(
            "Look",
            listOf(
                WItem("Fill the widget", "Scale the text up to the space the launcher gives it.", fill, { fill = it; HudPrefs.setFill(c, it); refresh() }),
                WItem("Material You accents", "On the date numeral, the weather bubble and the action pills.", you, { you = it; HudPrefs.setMaterialYou(c, it); refresh() }),
            ),
        )
        WCard("Text colour", "Auto asks the system whether your wallpaper is light and writes in dark text if so, light text if not. Or fix it.", on = null) {
            WChips(listOf("Auto", "Light", "Dark"), ink) { ink = it; HudPrefs.setInk(c, it); refresh() }
        }

        WBlock(
            "Debug",
            listOf(
                WItem("Smartspacer and permissions", "Access, status and the debug dump.", onClick = { go(Screen.Connections) }),
                WItem("Copy charging info", "For debugging.", onClick = { copy(c, "Charging info", HudSources.chargingDump(c)) }),
                WItem("Show widget bounds", "A thin red outline at the edge of the HUD's picture, to see where the launcher leaves a margin.", bounds, {
                    bounds = it; HudPrefs.setShowBounds(c, it); refresh()
                }),
            ),
        )
    }
}

/** A row of preset values for one number setting of the HUD's own sources. */
@Composable
private fun HudNumber(label: String, key: String, def: Int, values: List<Int>, show: (Int) -> String, hint: String? = null, onDone: () -> Unit) {
    val c = LocalContext.current
    var v by remember { mutableIntStateOf(HudNativePrefs.num(c, key, def)) }
    WSetting(label, hint) {
        WChips(values.map(show), values.indexOf(v).coerceAtLeast(0)) { v = values[it]; HudNativePrefs.setNum(c, key, v); onDone() }
    }
}

@Composable
private fun HudComplicationsScreen(onBack: () -> Unit, go: (Screen) -> Unit) {
    val c = LocalContext.current
    fun refresh() { HudWidget().refreshAll(c.applicationContext); HudNative.armEdges(c.applicationContext); Preview.bump() }
    fun flag(key: String, def: Boolean) = HudNativePrefs.flag(c, key, def)
    var sun by remember { mutableStateOf(flag(HudNativePrefs.SUN, true)) }
    var bday by remember { mutableStateOf(flag(HudNativePrefs.BDAY, true)) }
    var steps by remember { mutableStateOf(flag(HudNativePrefs.STEPS, true)) }
    var aqi by remember { mutableStateOf(flag(HudNativePrefs.AQI, true)) }
    var rain by remember { mutableStateOf(flag(HudNativePrefs.RAIN, true)) }
    var event by remember { mutableStateOf(flag(HudNativePrefs.EVENT, true)) }
    var alarm by remember { mutableStateOf(flag(HudNativePrefs.ALARM, true)) }
    var bed by remember { mutableIntStateOf(HudNativePrefs.num(c, HudNativePrefs.BED_MODE, 0)) }
    var foot by remember { mutableStateOf(flag(HudFootball.FOOT, true)) }
    var crest by remember { mutableIntStateOf(HudNativePrefs.num(c, HudFootball.FOOT_CREST, HudFootball.CREST_MONO)) }
    var stepsSrc by remember { mutableIntStateOf(HudNativePrefs.num(c, HudNativePrefs.STEPS_SRC, 0)) }
    var layout by remember { mutableIntStateOf(HudPrefs.musicLayout(c)) }
    var control by remember { mutableIntStateOf(HudPrefs.musicControl(c)) }
    var dropArtist by remember { mutableStateOf(HudPrefs.dropArtistFirst(c)) }
    var notif by remember { mutableIntStateOf(HudPrefs.notifStyle(c)) }
    var streakMarks by remember { mutableIntStateOf(HudPrefs.streakMarks(c)) }
    var lowLine by remember { mutableIntStateOf(HudPrefs.lowChargeLine(c)) }
    var chargeTime by remember { mutableStateOf(HudPrefs.chargeTime(c)) }
    var goalLook by remember { mutableIntStateOf(HudNativePrefs.num(c, HudFootball.FOOT_GOAL_LOOK, 0)) }
    var buds by remember { mutableStateOf(flag(HudBluetooth.FLAG, true)) }
    var budsGranted by remember { mutableStateOf(HudBluetooth.granted(c)) }
    val budsAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { budsGranted = it; refresh() }
    var aqiScale by remember { mutableIntStateOf(HudNativePrefs.num(c, HudNativePrefs.AQI_SCALE, Aqi.US)) }
    var hcGranted by remember { mutableStateOf(false) }
    val hcAsk = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        hcGranted = it.contains(HudHealth.STEPS_PERMISSION)
        refresh()
    }
    LaunchedEffect(stepsSrc) {
        if (stepsSrc == 1) hcGranted = withContext(Dispatchers.IO) { HudHealth.granted(c) }.contains(HudHealth.STEPS_PERMISSION)
    }
    val min = { m: Int -> "$m min" }
    val clock = { m: Int -> "%02d:%02d".format(m / 60, m % 60) }

    WSubFrame(onBack, pinned = { PreviewStage(listOf(Kinds.Hud), title = "Complications") }) {
        WCaption("Each one appears only while it is relevant, then leaves so the space goes to something else")
        WButton("Try them with sample data", { go(Screen.HudTest) }, filled = false)

        WLabel("On the clock")
        WCard("Sunrise and sunset", "SUNSET IN 20 MIN, then the time until the window closes.", sun, { sun = it; HudNativePrefs.setFlag(c, HudNativePrefs.SUN, it); refresh() }) {
            HudNumber("Look", HudNativePrefs.LOOK_SUN, 0, listOf(0, 1, 2), { listOf("Classic", "Gauge", "Vary by day")[it] }, "Gauge: the name in a pill that fills as it comes.") { refresh() }
            HudNumber("Starts before", HudNativePrefs.SUN_BEFORE, 30, listOf(15, 30, 45, 60), min) { refresh() }
            HudNumber("Stays after", HudNativePrefs.SUN_AFTER, 15, listOf(0, 15, 30), min) { refresh() }
        }
        WCard("Bedtime", "BEDTIME IN 25 MIN, until the time you go to bed.", bed != 0, {
            bed = if (it) 1 else 0; HudNativePrefs.setNum(c, HudNativePrefs.BED_MODE, bed); refresh()
        }) {
            WSetting("Bedtime comes from", "Digital Wellbeing's bedtime is read through Do Not Disturb access; the set time is the fallback.") {
                WChips(listOf("A set time", "Digital Wellbeing"), (bed - 1).coerceAtLeast(0)) { bed = it + 1; HudNativePrefs.setNum(c, HudNativePrefs.BED_MODE, bed); refresh() }
            }
            HudNumber("Set time", HudNativePrefs.BED_MIN, 23 * 60, listOf(21 * 60, 21 * 60 + 30, 22 * 60, 22 * 60 + 30, 23 * 60, 23 * 60 + 30), clock) { refresh() }
            HudNumber("Starts before", HudNativePrefs.BED_LEAD, 30, listOf(15, 30, 45, 60), min) { refresh() }
            WButton("Copy bedtime info", { copy(c, "Bedtime info", HudNative.bedtimeDump(c)) }, filled = false)
        }
        WCard("Next event", "From the calendar. Ambient until ten minutes before, then urgent.", event, { event = it; HudNativePrefs.setFlag(c, HudNativePrefs.EVENT, it); refresh() }) {
            HudNumber("Starts before", HudNativePrefs.EVENT_LEAD, 60, listOf(30, 60, 90, 120), min) { refresh() }
        }
        WCard("Alarm", "ALARM IN 1H 20M before the next alarm clock.", alarm, { alarm = it; HudNativePrefs.setFlag(c, HudNativePrefs.ALARM, it); refresh() }) {
            HudNumber("Starts before", HudNativePrefs.ALARM_LEAD, 120, listOf(60, 120, 240), min) { refresh() }
        }

        WLabel("People and play")
        WCard("Birthdays", "From midnight, from the Birthdays calendar. A tap dismisses it for the day.", bday, { bday = it; HudNativePrefs.setFlag(c, HudNativePrefs.BDAY, it); refresh() }) {
            HudNumber("Until", HudNativePrefs.BDAY_END, 9, listOf(8, 9, 10, 12), { "%02d:00".format(it) }) { refresh() }
        }
        WCard(
            "Football", "ARS 2 (67') 1 CHE for the team set in the Team widget. A live match is urgent.", foot,
            {
                foot = it; HudNativePrefs.setFlag(c, HudFootball.FOOT, it)
                kotlin.concurrent.thread { HudFootball.sync(c.applicationContext); HudWidget().refreshAll(c.applicationContext) }
                refresh()
            },
        ) {
            WSetting("Crests", "The first thing to go when the line gets too long.") {
                WChips(listOf("None", "Colour", "Mono", "In a ring"), crest) { crest = it; HudNativePrefs.setNum(c, HudFootball.FOOT_CREST, it); refresh() }
            }
            WSetting("A goal", "The new number goes into a pill or a burst for two minutes.") {
                WChips(listOf("Pill", "Burst"), goalLook) { goalLook = it; HudNativePrefs.setNum(c, HudFootball.FOOT_GOAL_LOOK, it); refresh() }
            }
            HudNumber("Starts before kickoff", HudFootball.FOOT_BEFORE, 180, listOf(60, 120, 180, 240), min) { refresh() }
            HudNumber("Stays after full time", HudFootball.FOOT_AFTER, 180, listOf(60, 180, 360), min) { refresh() }
        }

        WLabel("Music and messages")
        WCard("Now playing", "One line when it fits, otherwise the artist goes under the title.", on = null) {
            WSetting("Style") {
                WPick(
                    listOf(
                        "Vary by track", "Title, then artist", "TITLE (BY) ARTIST", "TITLE © [ARTIST]",
                        "TITLE + progress rings + ARTIST", "TITLE + album-art strip + ARTIST",
                    ),
                    layout,
                ) { layout = it; HudPrefs.setMusicLayout(c, it); refresh() }
            }
            WSetting("Button") {
                WPick(listOf("Arrow (opens the player)", "Pause pill", "Cassette pill (pause)", "Previous, pause, next"), control) { control = it; HudPrefs.setMusicControl(c, it); refresh() }
            }
            WSetting("Artist when space is short") {
                WChips(listOf("Keep", "Drop first"), if (dropArtist) 1 else 0) { dropArtist = it == 1; HudPrefs.setDropArtistFirst(c, dropArtist); refresh() }
            }
        }
        WCard("Notifications", "Which apps are waiting: a chip with an icon and a count for each, or one small Material shape for each after the date line. An app keeps its shape; there is no colour and no count, on purpose.", on = null) {
            WSetting("Shown as") {
                WChips(listOf("Chips line", "Shapes on the date line"), notif) { notif = it; HudPrefs.setNotifStyle(c, it); refresh() }
            }
            WButton("Apps that get one", { go(Screen.ChipApps) }, filled = false)
        }

        WLabel("On the phone")
        WCard("Charging", "The USB-C port as a battery: it fills in when you plug in, with the level over it in the accent colour.", on = null) {
            WSetting("At low charge it shows", "The port glyph appears at 20% or less.") {
                WChips(listOf("PLUG IN", "The level", "Both"), lowLine) { lowLine = it; HudPrefs.setLowChargeLine(c, it); refresh() }
            }
            WSetting("Time to full") {
                WChips(listOf("Hidden", "FULL IN"), if (chargeTime) 1 else 0) { chargeTime = it == 1; HudPrefs.setChargeTime(c, chargeTime); refresh() }
            }
        }
        WCard("Earbuds battery", "A ring with the charge when your earbuds connect, and again whenever it runs low (20% or less). Earbuds and headphones only, for now.", buds, { buds = it; HudNativePrefs.setFlag(c, HudBluetooth.FLAG, it); refresh() }) {
            WButton(
                if (budsGranted) "Nearby devices: allowed" else "Allow Nearby devices",
                { if (!budsGranted) budsAsk.launch(Manifest.permission.BLUETOOTH_CONNECT) },
                filled = !budsGranted,
            )
        }
        WCard("Streaks", "From 22:00, how the streaks still open tonight are marked, on one line.", on = null) {
            WPick(listOf("Two rows of dots", "Tally marks", "Finger counting", "Icons of the apps left", "Slanted stripes"), streakMarks) { streakMarks = it; HudPrefs.setStreakMarks(c, it); refresh() }
        }

        WLabel("Body and air")
        WCard("Steps", "A shoe, the count, and a thumbs up once the goal is reached.", steps, { steps = it; HudNativePrefs.setFlag(c, HudNativePrefs.STEPS, it); refresh() }) {
            HudNumber("Look", HudNativePrefs.LOOK_STEPS, 0, listOf(0, 1, 2), { listOf("Classic", "Gauge", "Vary by day")[it] }, "Gauge: the count in a pill filled toward the goal.") { refresh() }
            HudNumber("Goal", HudNativePrefs.STEPS_GOAL, 10_000, listOf(6_000, 8_000, 10_000, 12_000), { "%,d".format(it) }) { refresh() }
            WSetting("Counted by", "The phone's step sensor needs no account. Health Connect matches your watch or Google Fit.") {
                WChips(listOf("This phone", "Health Connect"), stepsSrc) { stepsSrc = it; HudNativePrefs.setNum(c, HudNativePrefs.STEPS_SRC, it); refresh() }
            }
            if (stepsSrc == 1) {
                WButton(
                    if (hcGranted) "Health Connect: allowed" else if (HudHealth.available(c)) "Allow Health Connect" else "Health Connect is not available",
                    { if (HudHealth.available(c)) hcAsk.launch(HudHealth.PERMISSIONS) },
                    filled = !hcGranted,
                )
            }
        }
        WCard("Air quality", "A mask and the index, only while it is high.", aqi, { aqi = it; HudNativePrefs.setFlag(c, HudNativePrefs.AQI, it); refresh() }) {
            WSetting("Scale", "India's index is worked out from 24 hours of PM2.5 and PM10, as the CPCB defines it.") {
                WChips(listOf("US AQI", "India (national AQI)"), aqiScale) { aqiScale = it; HudNativePrefs.setNum(c, HudNativePrefs.AQI_SCALE, it); refresh() }
            }
            HudNumber("Look", HudNativePrefs.LOOK_AQI, 0, listOf(0, 1, 2), { listOf("Classic", "Gauge", "Vary by day")[it] }, "Gauge: the index in a pill filled to where it sits on its scale.") { refresh() }
            if (aqiScale == Aqi.US) HudNumber("Shows from", HudNativePrefs.AQI_THR, 150, listOf(100, 150, 200, 300), { "$it" }) { refresh() }
            else HudNumber("Shows from", HudNativePrefs.AQI_THR_IN, 200, listOf(100, 200, 300, 400), { "$it" }) { refresh() }
            HudNumber("Leaves when it drops by", HudNativePrefs.AQI_MARGIN, 5, listOf(0, 5, 10, 20), { "$it" }, "Keeps it from flickering around the limit.") { refresh() }
        }
        WCard("Rain soon", "RAIN IN 20 MIN when rain is on its way and it is not raining yet.", rain, { rain = it; HudNativePrefs.setFlag(c, HudNativePrefs.RAIN, it); refresh() }) {
            HudNumber("Looks ahead", HudNativePrefs.RAIN_WIN, 60, listOf(30, 60, 90, 120), min) { refresh() }
        }

        WLabel("Behaviour")
        WCard("Ambient items", "Steps, countdowns and the alarm step aside after a few unlocks and come back when they change.", on = null) {
            HudNumber("Step aside after", HudNativePrefs.SEEN_N, 3, listOf(0, 1, 3, 5), { if (it == 0) "Never" else "$it unlocks" }) { refresh() }
        }
    }
}

/** Puts one sample complication on the HUD (preview and home screen) for ten minutes, to check its look. */
@Composable
private fun HudTestScreen(onBack: () -> Unit) {
    val c = LocalContext.current
    var active by remember { mutableStateOf(HudMock.current(c)) }
    LaunchedEffect(active) {            // the crests of a football sample arrive a moment after the sample itself
        delay(1500); Preview.bump()
        delay(2500); Preview.bump()
    }
    WSubFrame(onBack, pinned = { PreviewStage(listOf(Kinds.Hud), title = "Test") }) {
        WCaption("Sample data on the HUD for ten minutes, then it goes by itself")
        if (active != null) {
            WButton("Stop the sample", { HudMock.set(c, null); active = null; Preview.bump() })
        }
        for (g in HudMock.GROUPS) {
            WPlate(g.title) {
                WChips(g.cases.map { it.label }, g.cases.indexOfFirst { it.id == active }) { i ->
                    val id = g.cases[i].id
                    if (active == id) { HudMock.set(c, null); active = null } else { HudMock.set(c, id); active = id }
                    Preview.bump()
                }
            }
        }
    }
}

/** Which buttons the HUD remote widget shows, and how big each one is. */
@Composable
private fun HudRemoteScreen(onBack: () -> Unit) {
    val c = LocalContext.current
    fun refresh() { HudRemoteWidget().refreshAll(c.applicationContext) }
    WSubFrame(onBack, pinned = { PreviewStage(emptyList(), title = "Remote") }, startOpen = true) {
        WCaption("Buttons for the HUD remote widget. Resize the widget and the grid follows; what a button does shows on the HUD. Every button is also a Quick Settings tile: add it from the panel's edit screen.")
        for (t in HudTools.ALL) {
            var on by remember { mutableStateOf(HudTools.enabled(c, t.id)) }
            var wide by remember { mutableStateOf(HudTools.wide(c, t.id)) }
            WCard(t.label, t.sub, on, { on = it; HudTools.setEnabled(c, t.id, it); refresh() }) {
                WSetting("Size") {
                    WChips(listOf("Small", "Wide"), if (wide) 1 else 0) { wide = it == 1; HudTools.setWide(c, t.id, wide); refresh() }
                }
            }
        }
        WBlock("Park here", listOf(WItem("Forget the parked spot", "Clears the saved car position.", onClick = { HudTools.forgetPark(c); refresh() })))
    }
}

@Composable
private fun ChipAppsScreen(onBack: () -> Unit) {
    val c = LocalContext.current
    var apps by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var chosen by remember { mutableStateOf(HudPrefs.chipApps(c) ?: HudSources.defaultChipApps()) }
    LaunchedEffect(Unit) { apps = withContext(Dispatchers.IO) { HudSources.candidateApps(c) } }

    WSubFrame(onBack, pinned = { PreviewStage(listOf(Kinds.Hud), title = "Chips") }) {
        WCaption("Which apps get a notification chip on the HUD")
        val list = apps
        if (list == null) {
            WCaption("loading apps…")
        } else {
            WBlock(
                "Apps",
                list.map { (pkg, label) ->
                    WItem(label, pkg, pkg in chosen, { on ->
                        chosen = if (on) chosen + pkg else chosen - pkg
                        HudPrefs.setChipApps(c, chosen)
                        HudWidget().refreshAll(c.applicationContext)
                        Preview.bump()
                    })
                },
            )
        }
    }
}

// ==========================================================
// HUD RANKING
// What the HUD is weighing right now: every block, best first, with its relevance class, the line it landed on, or
// that it was dropped. Read from the composer's last run, so it is exactly what the widget just drew.
// ==========================================================
@Composable
private fun HudRankScreen(onBack: () -> Unit) {
    val c = LocalContext.current
    val p = LocalW.current
    var snap by remember { mutableStateOf(HudComposer.last) }
    LaunchedEffect(Unit) { while (true) { snap = HudComposer.last; delay(800) } }

    WSubFrame(onBack, pinned = { PreviewStage(listOf(Kinds.Hud), title = "Ranking") }) {
        val s = snap
        if (s == null) {
            WCaption("The HUD has not drawn since the app started. Refresh it and this fills in.")
        } else {
            val placed = HudPlan.plan(s.content.blocks, s.slots).associateBy { it.block.id }
            WSpec(
                SpecItem(s.content.blocks.size.toString(), "considered"),
                SpecItem(placed.size.toString(), "shown"),
                SpecItem(s.slots.toString(), "body lines"),
            )
            WCaption("Class 0 is urgent, 1 contextual, 2 ambient, 3 low. A block takes the first free lines; striped ones found none.")
            WLabel("Blocks", count = s.content.blocks.size)
            val names = listOf("URGENT", "CONTEXT", "AMBIENT", "LOW")
            s.content.blocks.forEach { b ->
                val cls = s.classes[b.id] ?: 1
                val pl = placed[b.id]
                val words = b.segments.flatten().filterIsInstance<com.wdgts.hud.engine.Text>().joinToString(" ") { it.text }.ifBlank { b.id }
                val shape = RoundedCornerShape(30.dp)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .wSurface(shape)
                        .then(if (pl == null) Modifier.hatch(p.ink.copy(alpha = 0.2f)) else Modifier)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(cls.toString(), style = wDisplay(34, p.ink, wdth = 118f, lineHeight = 34, spacing = -1f))
                    Column(Modifier.weight(1f)) {
                        Text(words.uppercase(), style = wMono(13, p.ink, FontWeight.Bold, 0.4f), maxLines = 2)
                        Text("${b.id} · ${names.getOrElse(cls) { "RESTING" }}", style = wMono(10, p.soft, FontWeight.Medium, 1.2f), maxLines = 1)
                    }
                    Text(
                        if (pl == null) "DROPPED" else "LINE ${pl.start + 1}" + if (pl.lines > 1) "–${pl.start + pl.lines}" else "",
                        style = wMono(11, p.ink, FontWeight.Bold, 1f),
                    )
                }
            }
        }
        WButton("Refresh the HUD", { HudWidget().refreshAll(c.applicationContext); Preview.bump() })
    }
}

// ==========================================================
// BREATHE
// A guided-breathing circle that runs by itself on the home screen. The only setting is the pace; changing it rebuilds
// the drawn widget with that pattern's numbers.
// ==========================================================
@Composable
private fun BreatheScreen(onBack: () -> Unit) {
    val c = LocalContext.current
    var sel by remember { mutableIntStateOf(Prefs.breathePattern(c).coerceIn(0, BREATHE_PATTERNS.lastIndex)) }
    val p = BREATHE_PATTERNS[sel]

    WSubFrame(
        onBack,
        pinned = {
            PreviewStage(
                listOf(Kinds.Breathe), title = "Breathe",
                spec = listOf(SpecItem(p.total.toString(), "seconds a cycle", "S"), SpecItem("%.1f".format(p.perMinute), "breaths a minute")),
            )
        },
    ) {
        WCaption("On the home screen the drawing rests until you tap it. A tap starts about a minute of guided breathing, then it settles again. The picture above is the resting frame.")
        WLabel("Pace", count = BREATHE_PATTERNS.size)
        WPlate("Pattern · ${p.spoken}", p.blurb, count = BREATHE_PATTERNS.size) {
            WChips(BREATHE_PATTERNS.map { it.name }, sel) {
                sel = it
                Prefs.setBreathePattern(c, it)
                BreatheWidget.refreshAll(c)
                Preview.bump()
            }
        }
        WCaption("Needs Android 15 or newer, and a launcher that plays drawn widgets.")
        WButton("Add to home screen", { pinWidget(c, Kinds.Breathe) })
    }
}

// ==========================================================
// PANCHANG
// ==========================================================
private fun num(v: Double) = String.format(Locale.US, "%.4f", v)

/** A city drop-down (any of ~34,000, searchable) and two coordinate fields. Saved a moment after typing stops, so the widget is not redrawn on every key. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationEditor() {
    val c = LocalContext.current
    val p = LocalW.current
    var lat by remember { mutableStateOf(num(Prefs.lat(c))) }
    var lon by remember { mutableStateOf(num(Prefs.lon(c))) }
    val latV = lat.trim().toDoubleOrNull()
    val lonV = lon.trim().toDoubleOrNull()

    val cities by androidx.compose.runtime.produceState(emptyList<com.wdgts.core.Cities.City>()) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.wdgts.core.Cities.all(c) }
    }
    val current = remember(cities, latV, lonV) { if (latV != null && lonV != null) com.wdgts.core.Cities.near(cities, latV, lonV) else null }
    var query by remember { mutableStateOf("") }
    var typing by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }
    val matches = remember(cities, query) { com.wdgts.core.Cities.search(cities, query.substringBefore(',')) }

    var first by remember { mutableStateOf(true) }
    LaunchedEffect(lat, lon) {
        if (first) { first = false; return@LaunchedEffect }
        delay(700)
        val a = lat.trim().toDoubleOrNull(); val b = lon.trim().toDoubleOrNull()
        if (a != null && b != null) {
            Prefs.setLocation(c, a, b)
            TithiWidget.refreshAll(c.applicationContext)
            Preview.bump()
        }
    }

    WPlate("Location", "Sunrise, and the tithi at sunrise, are worked out for this point. City data from GeoNames.") {
        androidx.compose.material3.ExposedDropdownMenuBox(expanded = open && matches.isNotEmpty(), onExpandedChange = { open = it }) {
            WField(
                "City", if (typing) query else (current?.label ?: "Custom coordinates"),
                { query = it; typing = true; open = true },
                Modifier.menuAnchor(androidx.compose.material3.ExposedDropdownMenuAnchorType.PrimaryEditable).fillMaxWidth(),
                KeyboardType.Text,
            )
            ExposedDropdownMenu(
                expanded = open && matches.isNotEmpty(),
                onDismissRequest = { open = false; typing = false },
                shape = RoundedCornerShape(20.dp),
                containerColor = p.paper,
            ) {
                matches.forEach { m ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(m.label, style = wBody(15, 600, p.ink)) },
                        onClick = { lat = num(m.lat); lon = num(m.lon); typing = false; open = false },
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WField("Latitude", lat, { lat = it }, Modifier.weight(1f), KeyboardType.Text, error = latV == null)
            WField("Longitude", lon, { lon = it }, Modifier.weight(1f), KeyboardType.Text, error = lonV == null)
        }
    }
}


@Composable
private fun PanchangScreen(onBack: () -> Unit) {
    val c = LocalContext.current
    var purni by remember { mutableStateOf(Prefs.purnimanta(c)) }
    var shukla16 by remember { mutableStateOf(Prefs.shukla16(c)) }
    fun refresh() { TithiWidget.refreshAll(c.applicationContext); Preview.bump() }

    WSubFrame(onBack, pinned = { PreviewStage(listOf(Kinds.Tithi, Kinds.TithiEditorial), title = "Panchang", spec = listOf(SpecItem("%.2f".format(kotlin.math.abs(Prefs.lat(c))), "latitude", if (Prefs.lat(c) >= 0) "N" else "S"), SpecItem("%.2f".format(kotlin.math.abs(Prefs.lon(c))), "longitude", if (Prefs.lon(c) >= 0) "E" else "W"))) }) {
        WCaption("Tithi, paksha and month for the place below")
        LocationEditor()
        WBlock(
            "Naming and counting",
            listOf(
                WItem("Purnimanta month names", "Months end on the full moon (Drik's default).", purni, {
                    purni = it; Prefs.setPurnimanta(c, it); refresh()
                }),
                WItem("Count Shukla Paksha 16–30", "19 instead of 04, 20 instead of 05.", shukla16, {
                    shukla16 = it; Prefs.setShukla16(c, it); refresh()
                }),
            ),
        )
    }
}

// ==========================================================
// STREAKS
// ==========================================================
@Composable
private fun StreaksScreen(onBack: () -> Unit) {
    val c = LocalContext.current
    val today = remember { LocalDate.now().toEpochDay() }
    var shapes by remember { mutableStateOf(Prefs.streakShapes(c)) }
    var defs by remember { mutableStateOf(Streaks.list(c)) }
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<AppResolver.App>>(emptyList()) }
    LaunchedEffect(Unit) { apps = withContext(Dispatchers.IO) { AppResolver.launchers(c.applicationContext) } }
    fun commit(next: List<StreakDef>) {
        defs = next; Streaks.save(c, next); StreaksWidget.refreshAll(c.applicationContext); Preview.bump()
    }

    WSubFrame(onBack, pinned = { PreviewStage(listOf(Kinds.Streaks), height = 190.dp, title = "Streaks", spec = listOf(SpecItem(defs.size.toString(), "tiles"))) }) {
        WCaption("${defs.size} of $MAX_STREAKS tiles · the bigger the streak, the bigger its tile")
        WBlock(
            "Tiles",
            listOf(
                WItem("Material shapes on the small tiles", "Only the one-cell tiles; the big ones stay as they are.", shapes, {
                    shapes = it; Prefs.setStreakShapes(c, it); StreaksWidget.refreshAll(c.applicationContext); Preview.bump()
                }),
            ),
        )
        if (defs.size < MAX_STREAKS) {
            WPlate("Add an app", "Search the apps on this phone. The widget holds up to $MAX_STREAKS and re-fits its tiles to the number.") {
                WField("App name", query, { query = it }, Modifier.fillMaxWidth())
            }
            val hits = apps.filter { a -> query.isNotBlank() && a.label.contains(query.trim(), ignoreCase = true) && defs.none { it.pkg == a.pkg } }.take(6)
            if (hits.isNotEmpty()) WBlock("Apps", hits.map { a -> WItem(a.label, a.pkg, onClick = { commit(defs + Streaks.defFor(a.pkg, a.label)); query = "" }) })
        } else WCaption("$MAX_STREAKS tiles is all the widget holds. Remove one to add another.")
        WLabel("Rules", count = defs.size)
        defs.forEach { def ->
            androidx.compose.runtime.key(def.id) { StreakCard(def, today, onRemove = { commit(defs.filter { it.id != def.id }) }) }
        }
    }
}

@Composable
private fun StreakCard(def: StreakDef, today: Long, onRemove: () -> Unit) {
    val c = LocalContext.current
    val p = LocalW.current
    val v = remember { Streaks.state(c, def, today) }
    val r = remember { Streaks.rule(c, def) }
    var open by remember { mutableStateOf(false) }
    var count by remember { mutableStateOf(v.count.toString()) }
    var shields by remember { mutableStateOf(v.shields.toString()) }
    var earn by remember { mutableStateOf(r.earn.toString()) }
    var cap by remember { mutableStateOf(r.cap.toString()) }
    var grace by remember { mutableStateOf(r.grace.toString()) }
    var reset by remember { mutableStateOf(r.autoReset) }

    var first by remember { mutableStateOf(true) }
    LaunchedEffect(count, shields, earn, cap, grace, reset) {
        if (first) { first = false; return@LaunchedEffect }
        delay(600)
        fun i(s: String) = s.trim().toIntOrNull() ?: 0
        Streaks.setRule(c, def, Streaks.Rule(i(earn), i(cap), i(grace), reset))
        Streaks.setCount(c, def, i(count), i(shields))
        StreaksWidget.refreshAll(c.applicationContext)
        Preview.bump()
    }

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        WRow(
            WItem(
                def.label, "${count.ifBlank { "0" }} days · ${shields.ifBlank { "0" }} shields",
                onClick = { open = !open }, value = if (open) "close" else "edit", valueMuted = !open,
            ),
            groupCorners(0, if (open) 2 else 1),
        )
        if (open) {
            WPlate {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WField("Count", count, { count = it }, Modifier.weight(1f), KeyboardType.Number)
                    WField("Shields", shields, { shields = it }, Modifier.weight(1f), KeyboardType.Number)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WField("Earn / day", earn, { earn = it }, Modifier.weight(1f), KeyboardType.Number)
                    WField("Max", cap, { cap = it }, Modifier.weight(1f), KeyboardType.Number)
                    WField("Free", grace, { grace = it }, Modifier.weight(1f), KeyboardType.Number)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Reset on misses", style = wBody(16, 700))
                        Text("Off: the count simply waits for you.", style = wBody(13, 500, p.soft, 18))
                    }
                    WSwitch(reset, { reset = it })
                }
                WButton("Remove from the widget", onRemove, Modifier.fillMaxWidth(), filled = false)
            }
        }
    }
}

// ==========================================================
// COUNTDOWN
// ==========================================================
@Composable
private fun CountdownScreen(onBack: () -> Unit) {
    val c = LocalContext.current
    var start by remember { mutableStateOf(LocalDate.ofEpochDay(Prefs.cdStart(c)).toString()) }
    var end by remember { mutableStateOf(LocalDate.ofEpochDay(Prefs.cdEnd(c)).toString()) }
    var quote by remember { mutableStateOf(Prefs.cdQuote(c)) }
    val startDate = runCatching { LocalDate.parse(start.trim()) }.getOrNull()
    val endDate = runCatching { LocalDate.parse(end.trim()) }.getOrNull()

    var first by remember { mutableStateOf(true) }
    LaunchedEffect(start, end, quote) {
        if (first) { first = false; return@LaunchedEffect }
        delay(700)
        if (startDate != null && endDate != null) {
            Prefs.setCountdown(c, startDate.toEpochDay(), endDate.toEpochDay(), quote)
            CountdownBrutalWidget().refreshAll(c.applicationContext)
            CountdownShapeWidget().refreshAll(c.applicationContext)
            Preview.bump()
        }
    }

    WSubFrame(onBack, pinned = { PreviewStage(listOf(Kinds.CountdownSwiss, Kinds.CountdownShape, Kinds.CountdownGiant), title = "Countdown", spec = listOf(SpecItem((Prefs.cdEnd(c) - java.time.LocalDate.now().toEpochDay()).coerceAtLeast(0).toString(), "days left", "D"))) }) {
        if (startDate != null && endDate != null) {
            val total = endDate.toEpochDay() - startDate.toEpochDay()
            val left = (endDate.toEpochDay() - LocalDate.now().toEpochDay()).coerceAtLeast(0)
            WCaption("$left of $total days left")
        } else WCaption("Two widgets, one span")
        WPlate("Span", "Year-month-day, for example 2026-12-31.") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WField("Start", start, { start = it }, Modifier.weight(1f), error = startDate == null)
                WField("End", end, { end = it }, Modifier.weight(1f), error = endDate == null)
            }
        }
        WPlate("Quote") { WField("Shown on the widget", quote, { quote = it }) }
    }
}

// ==========================================================
// SPORTS
// ==========================================================
@Composable
private fun SportsScreen(onBack: () -> Unit) {
    val c = LocalContext.current
    var team by remember { mutableStateOf(Prefs.teamId(c)) }
    var tag by remember { mutableStateOf(Prefs.homeTag(c)) }
    var you by remember { mutableStateOf(Prefs.sportsMaterialYou(c)) }
    fun refresh() { TeamWidget().refreshAll(c.applicationContext); F1Widget().refreshAll(c.applicationContext); Preview.bump() }

    var query by remember { mutableStateOf("") }
    var teams by remember { mutableStateOf<List<MonoCrest.Team>>(emptyList()) }
    LaunchedEffect(Unit) { teams = withContext(Dispatchers.IO) { MonoCrest.teams(c.applicationContext) } }
    val current = teams.firstOrNull { it.id == team.trim() }
    fun pick(t: MonoCrest.Team) {
        team = t.id
        if (t.id == "359") { if (tag.isBlank() || tag == "HOME") tag = "N5" } else if (tag.isBlank() || tag == "N5") tag = "HOME"
        query = ""
    }

    var first by remember { mutableStateOf(true) }
    LaunchedEffect(team, tag) {
        if (first) { first = false; return@LaunchedEffect }
        delay(700)
        val id = team.trim()
        val changed = id != Prefs.teamId(c)
        Prefs.setTeamId(c, id); Prefs.setHomeTag(c, tag.trim())
        // another team: what was fetched is the old team's match, so drop it and fetch the new one's
        if (changed) { Prefs.setMatchJson(c, null); Prefs.setLiveLeague(c, null); TeamWidget().resync(c.applicationContext) }
        refresh()
    }

    WSubFrame(onBack, pinned = { PreviewStage(listOf(Kinds.Team, Kinds.F1), title = "Sports", spec = listOf(SpecItem(Prefs.teamId(c).toString(), "team id"))) }) {
        WCaption("Team match and F1")
        WPlate("Team", "Type a club or national team. The home tag is the short code shown for home games.") {
            WField("Team name", query, { query = it }, Modifier.fillMaxWidth())
            WCaption(if (current != null) "Showing ${current.name} (${current.countryName}), ESPN id $team" else "ESPN id $team")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WField("ESPN team id", team, { team = it }, Modifier.weight(1f), KeyboardType.Number)
                WField("Home tag", tag, { tag = it }, Modifier.weight(1f))
            }
        }
        val found = MonoCrest.search(teams, query)
        if (found.isNotEmpty()) WBlock("Teams", found.map { t -> WItem(t.name, t.countryName, onClick = { pick(t) }) })
        WBlock(
            "Colours",
            listOf(
                WItem("Material You colours", "Off: fixed ink, paper and acid green.", you, {
                    you = it; Prefs.setSportsMaterialYou(c, it); refresh()
                }),
            ),
        )
        WBlock(
            "Debugging",
            listOf(WItem("Copy ESPN fetch info", "What the last fetch returned, for debugging.", onClick = { copy(c, "ESPN fetch", Prefs.espnDebug(c)) })),
        )
    }
}

// ==========================================================
// MUSIC
// ==========================================================
@Composable
private fun MusicScreen(onBack: () -> Unit, go: (Screen) -> Unit) {
    val c = LocalContext.current
    // Frame keeps its controls switch under its class name; a tap on the widget's corner flips it too.
    var frameControls by remember { mutableStateOf(Prefs.musicControls(c, "MusicFrameWidget")) }
    var lyrics by remember { mutableStateOf(MusicPrefs.lyrics(c)) }
    var hideDup by remember { mutableStateOf(MusicPrefs.hideDuplicates(c)) }
    var artist by remember { mutableStateOf(MusicPrefs.depthArtist(c)) }
    var style by remember { mutableIntStateOf(MusicPrefs.buttonStyle(c)) }
    fun refresh() { MusicWidgets.refreshAll(c.applicationContext); Preview.bump() }

    WSubFrame(onBack, pinned = { PreviewStage(listOf(Kinds.MusicDepth, Kinds.MusicFrame, Kinds.MusicRound), title = "Music", spec = listOf(SpecItem("3", "widgets"))) }) {
        WCaption("Preview shows the idle card when nothing is playing")
        WBlock(
            "Depth",
            listOf(
                WItem("Synced lyrics", "The line being sung, above the buttons. Looked up on LRCLIB, one request per song.", lyrics, {
                    lyrics = it; MusicPrefs.setLyrics(c, it); refresh()
                }),
                WItem("Show the artist (Depth)", "The small line above the title. Off gives the title the room.", artist, {
                    artist = it; MusicPrefs.setDepthArtist(c, it); refresh()
                }),
                WItem("Hide what the cover already says", "Leave out the title or the artist line when the cover shows it in readable lettering.", hideDup, {
                    hideDup = it; MusicPrefs.setHideDuplicates(c, it); refresh()
                }),
                WItem("Copy music debug", "The art and cut-out the Depth widget is using, for a wrong cut-out.", onClick = { copy(c, "Music debug", MusicState.debug()) }),
            ),
        )
        WPlate("Depth buttons", "Colours taken from the cover, or frosted glass over it.") {
            WChips(listOf("Cover colours", "Glass"), style) { style = it; MusicPrefs.setButtonStyle(c, it); refresh() }
        }
        WBlock(
            "Frame",
            listOf(
                WItem("Show controls", "Previous, pause and next in place of the cover.", frameControls, { on ->
                    frameControls = on
                    Prefs.setMusicControls(c, "MusicFrameWidget", on)
                    refresh()
                }),
            ),
        )
        WCaption("Round shows its shape frame while a song plays and the contour lines when it does not.")
        WBlock(
            "Elsewhere",
            listOf(WItem("Now playing on the HUD", "Style and button are set on the HUD screen.", onClick = { go(Screen.Hud) })),
        )
    }
}

// ==========================================================
// STUDY (kanji)
// ==========================================================
@Composable
private fun StudyScreen(onBack: () -> Unit) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var level by remember { mutableIntStateOf(Prefs.jlpt(c).coerceIn(1, 5)) }
    var busy by remember { mutableStateOf(false) }

    fun sync() {
        scope.launch {
            busy = true
            withContext(Dispatchers.IO) { runCatching { KanjiWidget.sync(c.applicationContext) } }
            busy = false
            Preview.bump()
        }
    }

    WSubFrame(onBack, pinned = { PreviewStage(listOf(Kinds.Kanji, Kinds.KanjiGiant, Kinds.Examples), title = "Study", spec = listOf(SpecItem("N${Prefs.jlpt(c)}", "jlpt level"))) }) {
        WCaption("A kanji a day, and ten words that use it")
        WPlate("JLPT level", "Which level the daily kanji is drawn from. Tapping the level on the widget steps it down too.", count = 5) {
            WChips(listOf("N5", "N4", "N3", "N2", "N1"), 5 - level) { i ->
                level = 5 - i
                Prefs.setJlpt(c, level)
                refreshKanjiWidgets(c.applicationContext)
                Preview.bump()
                sync()
            }
        }
        WBlock(
            "Data",
            listOf(
                WItem(
                    "Refresh today's kanji", "Fetches again if the cache is stale.", onClick = { if (!busy) sync() },
                    value = if (busy) "Working" else "Go", valueMuted = busy,
                ),
            ),
        )
    }
}

// ==========================================================
// WIKIPEDIA
// ==========================================================
@Composable
private fun WikiScreen(onBack: () -> Unit) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }

    WSubFrame(onBack, pinned = { PreviewStage(listOf(Kinds.Wiki, Kinds.WikiBody), title = "Wikipedia") }) {
        WCaption("An article a day, as a picture and as text")
        WBlock(
            "Article",
            listOf(
                WItem(
                    "Pick another article", "Same as tapping the widget. The cutout can take a few seconds.",
                    onClick = {
                        if (!busy) scope.launch {
                            busy = true
                            withContext(Dispatchers.IO) { runCatching { WikiWidget.sync(c.applicationContext, true) } }
                            busy = false
                            Preview.bump()
                        }
                    },
                    value = if (busy) "Fetching" else "Shuffle", valueMuted = busy,
                ),
            ),
        )
        WCaption("A new article arrives every day at midnight")
    }
}

// ==========================================================
// GALLERY
// ==========================================================
@Composable
private fun GalleryScreen(onBack: () -> Unit) {
    val c = LocalContext.current
    WSubFrame(onBack, pinned = { PreviewStage(emptyList(), title = "Widgets") }, startOpen = true) {
        WCaption("${Kinds.all.size} widgets · each preview is the real thing")
        Kinds.all.forEach { kind -> WidgetCard(kind) { pinWidget(c, kind) } }
    }
}

// ==========================================================
// ACCESS
// ==========================================================

/** The permission rows, shared by the Access screen and the intro. [ssTick] bumps when Smartspacer's dialog returns. */
@Composable
fun AccessBlocks(ssTick: Int) {
    val c = LocalContext.current
    val activity = c as? Activity
    var resume by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resume++ }

    val listenerOn = remember(resume) { NotificationManagerCompat.getEnabledListenerPackages(c).contains(c.packageName) }
    var calendarOn by remember(resume) {
        mutableStateOf(ContextCompat.checkSelfPermission(c, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED)
    }
    val calendarAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { calendarOn = it }
    var stepsOn by remember(resume) {
        mutableStateOf(ContextCompat.checkSelfPermission(c, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED)
    }
    val stepsAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { stepsOn = it }
    var locOn by remember(resume) {
        mutableStateOf(ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED)
    }
    val locAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { locOn = it }
    var nearbyOn by remember(resume) { mutableStateOf(HudBluetooth.granted(c)) }
    val nearbyAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { nearbyOn = it }
    val policyOn = remember(resume) { c.getSystemService(android.app.NotificationManager::class.java).isNotificationPolicyAccessGranted }

    var access by remember { mutableStateOf(Access.UNKNOWN) }
    LaunchedEffect(ssTick, resume) {
        access = HudSmartspacerSource.checkAccess(c)
        if (access == Access.GRANTED && HudPrefs.usesSmartspacer(c)) HudSmartspacerSource.start(c.applicationContext) { HudWidget().refreshAll(c.applicationContext) }
    }

    WBlock(
        "Permissions",
        listOf(
            WItem(
                "Notification access", "Media session, missed calls, counts and screen state.",
                onClick = { c.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                value = if (listenerOn) "Granted" else "Missing", valueMuted = !listenerOn,
            ),
            WItem(
                "Calendar", "The HUD shows your next event.",
                onClick = { if (!calendarOn) calendarAsk.launch(Manifest.permission.READ_CALENDAR) },
                value = if (calendarOn) "Granted" else "Missing", valueMuted = !calendarOn,
            ),
            WItem(
                "Physical activity", "Steps on the HUD, counted by the phone's step sensor.",
                onClick = { if (!stepsOn) stepsAsk.launch(Manifest.permission.ACTIVITY_RECOGNITION) },
                value = if (stepsOn) "Granted" else "Missing", valueMuted = !stepsOn,
            ),
            WItem(
                "Location", "Remembers where you parked (the Park here button of the HUD remote).",
                onClick = { if (!locOn) locAsk.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
                value = if (locOn) "Granted" else "Missing", valueMuted = !locOn,
            ),
            WItem(
                "Nearby devices", "The battery of your earbuds on the HUD.",
                onClick = { if (!nearbyOn) nearbyAsk.launch(Manifest.permission.BLUETOOTH_CONNECT) },
                value = if (nearbyOn) "Granted" else "Missing", valueMuted = !nearbyOn,
            ),
            WItem(
                "Do Not Disturb access", "Lets the HUD read Digital Wellbeing's bedtime. Optional: a set time works without it.",
                onClick = { c.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) },
                value = if (policyOn) "Granted" else "Missing", valueMuted = !policyOn,
            ),
        ),
    )
    WBlock(
        "Smartspacer (optional)",
        listOf(
            WItem(
                "Access",
                when (access) {
                    Access.NOT_INSTALLED -> "Not installed. The HUD works without it."
                    Access.NEEDS_PERMISSION -> "Installed. Tap to grant access."
                    Access.GRANTED -> "Connected, ${HudSmartspacerSource.targets.size} targets right now."
                    Access.UNKNOWN -> "Could not reach it. Open Smartspacer once, then come back."
                },
                onClick = {
                    if ((access == Access.NEEDS_PERMISSION || access == Access.UNKNOWN) && activity != null) HudSmartspacerSource.requestAccess(activity)
                },
                value = when (access) {
                    Access.GRANTED -> "Granted"
                    Access.NOT_INSTALLED -> "Absent"
                    else -> "Missing"
                },
                valueMuted = access != Access.GRANTED,
            ),
        ),
    )
}

@Composable
private fun ConnectionsScreen(ssTick: Int, onBack: () -> Unit) {
    val c = LocalContext.current
    WSubFrame(onBack, pinned = { PreviewStage(emptyList(), title = "Access") }, startOpen = true) {
        WCaption("What the HUD and music widgets are allowed to read")
        AccessBlocks(ssTick)
        WBlock(
            "Debug",
            listOf(WItem("Copy Smartspacer targets", "For debugging.", onClick = { copy(c, "Smartspacer targets", HudSmartspacerSource.dump()) })),
        )
    }
}

// ==========================================================
// LOOK
// ==========================================================
@Composable
private fun LookScreen(onBack: () -> Unit) {
    val c = LocalContext.current
    var sysFont by remember { mutableStateOf(Prefs.systemFont(c)) }
    var blackStyle by remember { mutableIntStateOf(Prefs.aodLook(c)) }
    val version = remember {
        runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName }.getOrNull() ?: "dev"
    }
    val appearance = listOf("system", "light", "dark")
    val themes = listOf("flow", "brick")

    WSubFrame(onBack, pinned = { PreviewStage(emptyList(), title = "Look") }, startOpen = true) {
        WCaption("This app only; the widgets have their own settings")
        WPlate("Appearance", "Follow the phone, or force one side.", count = 3) {
            WChips(listOf("System", "Light", "Dark"), appearance.indexOf(UiPrefs.appearance).coerceAtLeast(0)) {
                UiPrefs.setAppearance(c, appearance[it])
            }
        }
        WBlock(
            "App",
            listOf(
                WItem("Material You", "Swap black and white for the system accent colour.", UiPrefs.materialYou, { UiPrefs.setMaterialYou(c, it) }),
                WItem("Micrographics", "The small technical marks. Off keeps it clean.", UiPrefs.micro, { UiPrefs.setMicro(c, it) }),
                WItem("Reduce motion", "Skip the springs and entrances.", UiPrefs.reducedMotion, { UiPrefs.setReducedMotion(c, it) }),
                WItem("Haptics", "Taps and toggles.", UiPrefs.haptics, { UiPrefs.setHaptics(c, it) }),
            ),
        )
        WPlate("Black style", "Widgets drawn as white outlines on nothing, for black or dimmed wallpapers. Music, the HUD and Breathe keep their own look.", count = 3) {
            WChips(listOf("Off", "On", "Battery saver"), blackStyle) {
                blackStyle = it; Prefs.setAodLook(c, it); refreshEverything(c.applicationContext); Preview.bump()
            }
        }
        WBlock(
            "Widgets",
            listOf(
                WItem("System font", "Use the phone's font in widgets. The HUD and music keep theirs.", sysFont, {
                    sysFont = it; Prefs.setSystemFont(c, it); refreshEverything(c.applicationContext); Preview.bump()
                }),
            ),
        )
        WBlock(
            "Intro",
            listOf(WItem("Replay the intro", "Access, place and the widget gallery, once more.", onClick = { UiPrefs.setOnboarded(c, false) })),
        )
        WLabel("Fonts")
        WPlate {
            fun st(path: String) = if (WFonts.has(c, path)) "bundled" else "missing"
            SpecLine("Google Sans Flex", st("fonts/display.ttf"))
            SpecLine("Roboto Flex", st("fonts/roboto_flex.ttf"))
            SpecLine(
                "Geist Mono",
                if (runCatching { c.assets.list("fonts").orEmpty().any { it.contains("geist", true) && it.contains("mono", true) } }.getOrDefault(false)) "bundled" else "missing",
            )
        }
        WBlock("About", listOf(WItem("WDGTS", "Version $version")))
    }
}
