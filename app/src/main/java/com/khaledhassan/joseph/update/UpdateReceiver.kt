package com.khaledhassan.joseph.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * The Cancel button of the download notification.
 *
 * Not exported: only this app's own immutable PendingIntent
 * (UpdateProgressNotice) reaches it. It stops the system's download, forgets
 * it and removes the notice; if the sheet's loop is alive it sees the download
 * gone and says "cancelled" itself. The work runs on IO with goAsync(), as the
 * app's other receivers do, and finishes in `finally`.
 */
internal class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != UpdateProgressNotice.ACTION_CANCEL) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                UpdateDownload.cancel(context)
                UpdateProgressNotice.cancel(context)
            } finally {
                pending.finish()
            }
        }
    }
}
