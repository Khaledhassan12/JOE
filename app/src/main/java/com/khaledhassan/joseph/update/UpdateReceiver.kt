package com.khaledhassan.joseph.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * The Cancel button of the download notification.
 *
 * Not exported: only this app's own immutable PendingIntent
 * (UpdateProgressNotice) reaches it. It stops the system's download, forgets
 * it and removes the notice; if the sheet's loop is alive it sees the download
 * gone and says "cancelled" itself.
 */
internal class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != UpdateProgressNotice.ACTION_CANCEL) return
        UpdateDownload.cancel(context)
        UpdateProgressNotice.cancel(context)
    }
}
