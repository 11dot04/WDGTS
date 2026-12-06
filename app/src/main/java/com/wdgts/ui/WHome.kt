@file:OptIn(ExperimentalLayoutApi::class)

package com.wdgts.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.wdgts.core.Prefs
import com.wdgts.widgets.STREAKS
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.IsoFields
import java.util.Locale

// ==========================================================
// HOME
// The app speaks the HUD's language. A date line set the way the HUD sets it (plain words, a filled pill, an outlined
// pill, a block cursor), the real HUD live under it, and then every destination is a pill, packed into rows that hug
// their content and sit flush left and flush right in turn, like the Strava widget's bricks. A pill grows into its
// screen. In Flow the pills are filled and alternate with outlines; in Brick they are all outlines. A hatched pill
// is one that still needs something (access).
// ==========================================================
@Composable
fun WHome(go: (Screen, Offset) -> Unit) {
    val p = LocalW.current
    val c = LocalContext.current
    val view = LocalView.current
    val today = remember { LocalDate.now() }
    val now = remember { LocalTime.now() }
    val zone = remember {
        val tz = java.util.TimeZone.getDefault()
        tz.getDisplayName(tz.inDaylightTime(java.util.Date()), java.util.TimeZone.SHORT, Locale.ENGLISH)
    }
    val version = remember {
        runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName }.getOrNull() ?: "dev"
    }

    val listenerOn = NotificationManagerCompat.getEnabledListenerPackages(c).contains(c.packageName)
    val calendarOn = ContextCompat.checkSelfPermission(c, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
    val granted = (if (listenerOn) 1 else 0) + (if (calendarOn) 1 else 0)
    val daysLeft = (Prefs.cdEnd(c) - today.toEpochDay()).coerceAtLeast(0)

    val tint = remember(p.dark) { tintFor(hueFor("home"), p.dark) }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to tint.top, 0.7f to tint.bottom, 1f to tint.bottom))) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Spacer(Modifier.height(14.dp))

            // ---- the date line, as the HUD sets it
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                HeaderCell { Text(today.format(DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)).uppercase(), style = wMono(28, p.ink, FontWeight.Medium, 0f)) }
                HeaderCell { InlinePill(today.dayOfMonth.toString(), filled = true) }
                HeaderCell { InlinePill(today.format(DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)).uppercase(), filled = false) }
                HeaderCell {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(now.format(DateTimeFormatter.ofPattern("HH:mm")), style = wMono(28, p.ink, FontWeight.Medium, 0f))
                        Box(Modifier.size(width = 10.dp, height = 26.dp).background(p.ink))
                    }
                }
            }
            Text("WK ${today.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)} · $zone", style = wMono(11, tint.ink.copy(alpha = 0.7f), FontWeight.Medium, 1.4f))

            // ---- the HUD, live
            Spacer(Modifier.height(6.dp))
            if (UiPrefs.micro) Callout("HUD · LIVE")
            var heroAt by remember { mutableStateOf(Offset.Zero) }
            val heroShape = RoundedCornerShape(26.dp)
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(Kinds.Hud.ratio)
                    .onGloballyPositioned { heroAt = it.boundsInRoot().center }
                    .clip(heroShape)
                    .then(if (p.brick) Modifier.border(1.5.dp, p.ink, heroShape) else Modifier)
                    .clickable { view.tick(); go(Screen.Hud, heroAt) },
            ) {
                WidgetImage(Kinds.Hud, Modifier.fillMaxSize(), radius = 26.dp)
            }

            // ---- the wall
            WLabel("Widgets", count = 9)
            BrickRow {
                BrickPill("Panchang", icon = Icons.Rounded.NightsStay) { go(Screen.Panchang, it) }
                BrickPill("Streaks", "${STREAKS.size}", Icons.Rounded.LocalFireDepartment, hollow = true) { go(Screen.Streaks, it) }
            }
            BrickRow(end = true) {
                BrickPill("Countdown", "${daysLeft}D", Icons.Rounded.HourglassBottom, hollow = true) { go(Screen.Countdown, it) }
                BrickPill("Music", "3", Icons.Rounded.MusicNote) { go(Screen.Music, it) }
            }
            BrickRow {
                BrickPill("Sports", "F1", Icons.Rounded.SportsSoccer) { go(Screen.Sports, it) }
                BrickPill("Study", "N${Prefs.jlpt(c)}", Icons.Rounded.Translate, hollow = true) { go(Screen.Study, it) }
            }
            BrickRow(end = true) {
                BrickPill("Wikipedia", icon = Icons.Rounded.MenuBook, hollow = true) { go(Screen.Wiki, it) }
                BrickPill("Breathe", icon = Icons.Rounded.Air) { go(Screen.Breathe, it) }
            }
            BrickRow {
                BrickPill("Add", "${Kinds.all.size}", Icons.Rounded.Add, loud = true) { go(Screen.Gallery, it) }
            }

            WLabel("System", count = 3)
            BrickRow {
                BrickPill("Access", "$granted/2", Icons.Rounded.Key, hollow = true, hatched = granted < 2) { go(Screen.Connections, it) }
                BrickPill("Look", if (p.brick) "BRICK" else "FLOW", Icons.Rounded.Palette) { go(Screen.Look, it) }
            }
            BrickRow(end = true) {
                BrickPill("HUD ranking", "LIVE", Icons.Rounded.FormatListNumbered, hollow = true) { go(Screen.HudRank, it) }
            }

            Spacer(Modifier.height(10.dp))
            Text("WDGTS V$version", style = wMono(10, p.soft, FontWeight.Medium, 1.6f))
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** One row of the wall: pills hug their content and sit flush left, or flush right on every other row. */
@Composable
private fun BrickRow(end: Boolean = false, content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, if (end) Alignment.End else Alignment.Start),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

/**
 * One destination. [hollow] makes it an outline in Flow (Brick is always outlined), [loud] fills it solid, [hatched]
 * stripes it. It squares off a little while pressed. onClick hands back its centre, so the screen can grow out of it.
 */
@Composable
private fun BrickPill(
    label: String,
    sub: String? = null,
    icon: ImageVector? = null,
    hollow: Boolean = false,
    loud: Boolean = false,
    hatched: Boolean = false,
    onClick: (Offset) -> Unit,
) {
    val p = LocalW.current
    val view = LocalView.current
    val source = remember { MutableInteractionSource() }
    val t = pressMorph(source)
    var centre by remember { mutableStateOf(Offset.Zero) }
    val outlined = (hollow || p.brick) && !loud
    val shape = RoundedCornerShape((24f - 12f * t).dp)
    val fg = if (loud) p.onAcid else p.ink
    Row(
        Modifier
            .height(48.dp)
            .onGloballyPositioned { centre = it.boundsInRoot().center }
            .clip(shape)
            .background(if (loud) p.acid else if (outlined) Color.Transparent else p.surface)
            .then(if (outlined || loud) Modifier.border(1.5.dp, if (loud) p.acid else p.ink, shape) else Modifier)
            .then(if (hatched) Modifier.hatch(p.ink.copy(alpha = 0.22f)) else Modifier)
            .clickable(interactionSource = source, indication = null) { view.tick(); onClick(centre) }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(18.dp), tint = fg)
        Text(label.uppercase(), style = wDisplay(17, fg, wdth = 80f, lineHeight = 20, spacing = 0f), maxLines = 1, softWrap = false)
        if (sub != null) Text(sub.uppercase(), style = wMono(11, if (loud) p.onAcid else p.soft, FontWeight.Bold, 1f), maxLines = 1, softWrap = false)
    }
}

@Composable
private fun HeaderCell(content: @Composable () -> Unit) {
    Box(Modifier.height(44.dp), contentAlignment = Alignment.CenterStart) { content() }
}

/** A word set inside a pill, as the HUD sets a date: filled, or just an outline. */
@Composable
private fun InlinePill(text: String, filled: Boolean) {
    val p = LocalW.current
    Box(
        Modifier
            .clip(CircleShape)
            .background(if (filled) p.ink else Color.Transparent)
            .border(if (filled) 0.dp else 2.dp, p.ink, CircleShape)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = wMono(28, if (filled) p.paper else p.ink, FontWeight.Bold, 0f))
    }
}

/** A plus in a box, a dotted leader and a caption: the Nothing clockface's way of pointing at something. */
@Composable
private fun Callout(text: String) {
    val p = LocalW.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(22.dp)) {
            val w = 1.5f * density
            drawRect(p.soft, style = Stroke(w))
            val r = size.minDimension * 0.22f
            drawLine(p.soft, Offset(center.x - r, center.y), Offset(center.x + r, center.y), strokeWidth = w)
            drawLine(p.soft, Offset(center.x, center.y - r), Offset(center.x, center.y + r), strokeWidth = w)
        }
        Box(
            Modifier.width(36.dp).height(22.dp).drawBehind {
                drawLine(
                    p.soft, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 7f)),
                )
            },
        )
        Text(text.uppercase(), style = wMono(11, p.ink, FontWeight.Bold, 1.6f))
    }
}
