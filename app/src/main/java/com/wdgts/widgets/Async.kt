package com.wdgts.widgets

import android.content.BroadcastReceiver
import android.content.Context
import com.wdgts.f1.F1Widget
import com.wdgts.hud.HudWidget
import com.wdgts.music.MusicWidgets
import com.wdgts.sports.TeamWidget
import kotlin.concurrent.thread

/**
 * Runs [block] off the main thread while keeping the broadcast alive. The system gives a broadcast about 10 s before it
 * reports "not responding", so the broadcast is released after [BUDGET_MS] even if [block] (a slow network, a cold phone)
 * is still going; the work carries on in the background and the widget updates itself when it lands.
 */
private const val BUDGET_MS = 8_000L

fun BroadcastReceiver.async(block: () -> Unit) {
    val pr = goAsync()
    val released = java.util.concurrent.atomic.AtomicBoolean(false)
    fun release() { if (released.compareAndSet(false, true)) pr.finish() }
    val worker = thread(name = "wdgts-async") { try { block() } finally { release() } }
    thread(name = "wdgts-async-guard", isDaemon = true) { worker.join(BUDGET_MS); release() }
}

fun refreshKanjiWidgets(c: Context) {
    KanjiWidget.refreshAll(c)
    ExamplesWidget.refreshAll(c)
    KanjiGiantWidget().refreshAll(c)
}

fun refreshEverything(c: Context) {
    TithiWidget.refreshAll(c)
    StreaksWidget.refreshAll(c)
    refreshKanjiWidgets(c)
    CountdownBrutalWidget().refreshAll(c)
    CountdownShapeWidget().refreshAll(c)
    CountdownGiantWidget().refreshAll(c)
    TithiEditorialWidget().refreshAll(c)
    MusicWidgets.refreshAll(c)
    TeamWidget().refreshAll(c)
    F1Widget().refreshAll(c)
    HudWidget().refreshAll(c)
}
