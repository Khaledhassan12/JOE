package com.khaledhassan.joseph.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.khaledhassan.joseph.recordings.RecordingLibrary
import com.khaledhassan.joseph.ui.theme.Looks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors

/**
 * Joseph's home-screen widgets: the recorder's state, the newest recordings,
 * and how much has been recorded.
 *
 * Three widgets, each its own receiver (StatusWidget, RecordingsWidget,
 * StatsWidget), one refresh behind all of them. Built from the system's own
 * RemoteViews, so there is no library under them and nothing for the build to
 * add.
 *
 * WHEN THEY REFRESH. Whenever something they show changes in this process: a
 * recording saved or removed (RecordingLibrary.changed), the switch turned
 * (RecorderSwitch.set), the theme changed (Looks), and the recorder's own
 * round of checks (RecorderHealth.onRevive). Between those, Android's own
 * update every 30 minutes - the shortest it allows - and whenever the widget
 * is placed or resized. A widget is not live: the recorder stopping at a
 * moment nothing in this process sees is shown at the next of these.
 *
 * ONE AT A TIME. Refreshes queue behind a single thread, and the ones waiting
 * together run as one. With no widget on the home screen a refresh reads
 * nothing at all.
 */
object JosephWidgets {
    private const val TAG = "JemRec"

    /** What a broadcast receiver may take, with room left over: Android ends
     *  one that has run ten seconds. */
    private const val TIME_LIMIT_MS = 8_000L

    private val executor = Executors.newSingleThreadExecutor { Thread(it, "joseph-widgets") }
    private val waiting = ConcurrentLinkedQueue<() -> Unit>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** From the start of the process: redraw when a recording is saved or
     *  removed, and when the theme changes. Each refresh costs nothing while
     *  no widget is on the home screen. */
    fun keepFresh(context: Context) {
        val app = context.applicationContext
        scope.launch { RecordingLibrary.changed.collect { refresh(app) } }
        scope.launch { Looks.changes(app).collect { refresh(app) } }
    }

    /** Redraws every widget of Joseph's on the home screen, off the calling
     *  thread. [whenDone] runs after, whatever happened. */
    fun refresh(context: Context, whenDone: () -> Unit = {}) {
        val app = context.applicationContext
        waiting.add(whenDone)
        executor.execute {
            val batch = generateSequence { waiting.poll() }.toList()
            try {
                if (batch.isNotEmpty()) {
                    runCatching { runBlocking { withTimeoutOrNull(TIME_LIMIT_MS) { redraw(app) } } }
                        .onFailure { Log.w(TAG, "widgets: not redrawn", it) }
                }
            } finally {
                batch.forEach { it() }
            }
        }
    }

    private suspend fun redraw(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val statusIds = idsOf(context, manager, StatusWidget::class.java)
        val recordingsIds = idsOf(context, manager, RecordingsWidget::class.java)
        val statsIds = idsOf(context, manager, StatsWidget::class.java)
        if (statusIds.isEmpty() && recordingsIds.isEmpty() && statsIds.isEmpty()) return

        val snapshot = WidgetSnapshot.read(
            context,
            engine = statusIds.isNotEmpty() || recordingsIds.isNotEmpty(),
            recordings = recordingsIds.isNotEmpty() || statsIds.isNotEmpty(),
        )
        val palette = WidgetPalette.of(Looks.choice(context).lightDark)

        snapshot.status?.let { status ->
            statusIds.forEach { manager.updateAppWidget(it, WidgetViews.status(context, status, palette)) }
        }
        val latest = snapshot.latest
        val status = snapshot.status
        if (latest != null && status != null) {
            recordingsIds.forEach { id ->
                val rows = rowsThatFit(manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT))
                manager.updateAppWidget(id, WidgetViews.recordings(context, latest, status, rows, palette))
            }
        }
        snapshot.stats?.let { stats ->
            statsIds.forEach { manager.updateAppWidget(it, WidgetViews.stats(context, stats, palette)) }
        }
    }

    private fun idsOf(context: Context, manager: AppWidgetManager, provider: Class<*>): IntArray =
        manager.getAppWidgetIds(ComponentName(context, provider))

    /** How many recording rows a widget [heightDp] tall has room for, after
     *  its heading: at least one, at most all [LATEST_SHOWN]. A height not
     *  yet known (0) is the smallest the widget can be placed at. */
    internal fun rowsThatFit(heightDp: Int): Int = ((heightDp - HEADING_DP) / ROW_DP).coerceIn(1, LATEST_SHOWN)

    private const val HEADING_DP = 36
    private const val ROW_DP = 46
}
