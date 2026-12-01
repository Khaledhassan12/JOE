package com.khaledhassan.joseph.widget

import android.content.Context
import com.khaledhassan.joseph.capture.CaptureDaemon
import com.khaledhassan.joseph.recorder.RecorderSwitch
import com.khaledhassan.joseph.recordings.Recording
import com.khaledhassan.joseph.recordings.Recordings
import com.khaledhassan.joseph.setup.Setup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the status widget says: the same four answers the app's header gives. */
internal enum class EngineStatus {
    /** Setup was never finished, so there is no recorder to ask. */
    SETUP,

    /** The switch is off, in the app or in Quick Settings. */
    OFF,

    /** On, and the recorder answers: the next call is recorded. */
    READY,

    /** On, and the recorder does not answer. */
    CANNOT,
}

/** The newest recordings, for the list widget. */
internal const val LATEST_SHOWN = 4

/**
 * Everything the three widgets draw, read once so that a refresh asks the
 * phone one time however many widgets are on the home screen.
 *
 * Each part is read only when a widget on the screen shows it: the recorder
 * is asked over its socket, which takes a moment, and the recordings are
 * listed from the phone's storage, which takes longer.
 */
internal class WidgetSnapshot(
    val status: EngineStatus?,
    val latest: List<Recording>?,
    val stats: UsageStats?,
) {
    companion object {
        /** [engine] and [recordings] say which parts to read. */
        suspend fun read(context: Context, engine: Boolean, recordings: Boolean): WidgetSnapshot =
            withContext(Dispatchers.IO) {
                val status = if (engine) engineStatus(context) else null
                val all = if (recordings) Recordings.list(context) else null
                WidgetSnapshot(
                    status = status,
                    latest = all?.take(LATEST_SHOWN),
                    stats = all?.let { list ->
                        UsageStats.of(
                            list.map { UsageStats.Call(it.startedAtMillis, it.durationMillis) },
                            now = System.currentTimeMillis(),
                        )
                    },
                )
            }

        private suspend fun engineStatus(context: Context): EngineStatus = when {
            !Setup.isComplete(context) -> EngineStatus.SETUP
            !RecorderSwitch.isOn(context) -> EngineStatus.OFF
            // The confirmed answer, not one ping: a single missed ping is a
            // busy recorder, and the widget would say it cannot record.
            CaptureDaemon.isRunningConfirmed(context) -> EngineStatus.READY
            else -> EngineStatus.CANNOT
        }
    }
}
