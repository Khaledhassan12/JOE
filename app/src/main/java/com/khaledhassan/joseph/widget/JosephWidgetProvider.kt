package com.khaledhassan.joseph.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle

/**
 * What the three widgets share: placed, resized or due their periodic update,
 * each asks for the one refresh that redraws all of them. The receiver is
 * kept alive for it (goAsync), because the recorder is asked over a socket
 * and the recordings are listed from storage - more than a receiver's few
 * milliseconds.
 */
abstract class JosephWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        JosephWidgets.refresh(context) { pending.finish() }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        val pending = goAsync()
        JosephWidgets.refresh(context) { pending.finish() }
    }
}

/** The recorder's state: ready, off, cannot record, or setup not finished. */
class StatusWidget : JosephWidgetProvider()

/** The newest recordings, as many as the widget is tall enough for. */
class RecordingsWidget : JosephWidgetProvider()

/** Recordings today and in the last seven days, all of them, and their total time. */
class StatsWidget : JosephWidgetProvider()
