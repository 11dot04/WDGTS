package com.wdgts.core

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.PowerManager

/**
 * Whether anybody can be looking at a widget. With the screen off nothing is drawn: a refresh is skipped and remembered
 * ([stale]), and one pass at the next screen-on brings every widget up to date. That is what keeps the app quiet overnight.
 */
object Awake {
    @Volatile var stale = false

    fun interactive(c: Context): Boolean = c.getSystemService(PowerManager::class.java)?.isInteractive != false

    /** Redraw every widget once, if refreshes were skipped while the screen was off. */
    fun catchUp(c: Context) {
        // battery saver came on or went off: the black style (when it follows it) changes every widget, not only the ImageWidgets
        val lookChanged = Look.autoChanged(c)
        if (!stale && !lookChanged) return
        stale = false
        val app = c.applicationContext
        if (lookChanged) { com.wdgts.widgets.refreshEverything(app); return }
        val m = AppWidgetManager.getInstance(app)
        for (info in m.getInstalledProvidersForPackage(app.packageName, null)) {
            if (m.getAppWidgetIds(info.provider).isEmpty()) continue
            runCatching {
                (Class.forName(info.provider.className).getDeclaredConstructor().newInstance() as? com.wdgts.widgets.ImageWidget)?.refreshAll(app)
            }
        }
    }
}
