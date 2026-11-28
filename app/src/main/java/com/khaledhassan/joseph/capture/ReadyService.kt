package com.khaledhassan.joseph.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.khaledhassan.joseph.DeepLink
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.recorder.RecorderSwitch
import com.khaledhassan.joseph.setup.Setup

/**
 * Joseph's standing presence: a foreground service with one quiet, permanent
 * notification, for as long as Joseph is set up and switched on.
 *
 * WHY. A foreground service keeps the app's process at a high priority, which
 * is what keeps Android's idle clean-up and Doze from ending it between calls,
 * and the notification is the user's proof that Joseph is running (the user's
 * own request, 2026-11-28). It does the app side of the work no differently
 * from before: the recorder is still the shell-side daemon, and the
 * keep-alive jobs still revive it (RecorderKeepAlive). This service only keeps
 * the app warm and the notification up; it holds no wake lock and runs no loop.
 *
 * WHAT IT DOES NOT PROMISE. It does not beat a maker's app killer that
 * force-stops Joseph, the user's Battery setting Restricted, or the user
 * stopping the app from Android's Active apps list; a force-stopped app gets
 * no broadcast and starts nothing until it is opened. The notification says
 * only that Joseph is running, not that the recorder is up.
 *
 * STARTED where the recorder's keepers are armed - boot, an update, the
 * setup check, opening the app, On (RecorderLifecycle, Keeper.READY_SERVICE) -
 * and Android lets a boot or an update (BOOT_COMPLETED, MY_PACKAGE_REPLACED)
 * start a foreground service from the background (developer.android.com,
 * Android 12 behavior changes). Where Android refuses (a start from the
 * background that is not one of those), the start is only logged: the next
 * keeper tries again. STOPPED when the switch goes Off. START_STICKY, so
 * Android brings it back after it ends the process.
 *
 * The type is specialUse, as the call service's, which needs no permission the
 * app does not hold; the permission is declared already.
 */
class ReadyService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
        showNotification()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // startForegroundService owes a startForeground within seconds even
        // when the answer is "not wanted": it was given in onCreate, and is
        // taken away here.
        if (!wanted(this)) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        showNotification()
        return START_STICKY
    }

    private fun showNotification() {
        val notification = build(this)
        // The type exists from Android 14; before it a foreground service has
        // none to give (as CallMonitorService does).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val TAG = "JemRec"
        internal const val CHANNEL_ID = "jemrec.ready.v1"
        internal const val NOTIFICATION_ID = 7

        /** Set up, and switched on: the only time Joseph stands in the shade. */
        internal fun wanted(context: Context): Boolean =
            RecorderSwitch.isOn(context) && Setup.isComplete(context)

        /** Start it, where it is wanted. Android may refuse a start from the
         *  background; that is logged and left to the next keeper. */
        fun start(context: Context) {
            val app = context.applicationContext
            if (!wanted(app)) return
            runCatching { app.startForegroundService(Intent(app, ReadyService::class.java)) }
                .onFailure { Log.w(TAG, "ready service: Android would not start it (${it.javaClass.simpleName})") }
        }

        fun stop(context: Context) {
            val app = context.applicationContext
            runCatching { app.stopService(Intent(app, ReadyService::class.java)) }
        }

        internal fun ensureChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                Strings.get(R.string.readyservice_channel),
                // LOW: permanently there, so it never makes a sound.
                NotificationManager.IMPORTANCE_LOW,
            ).apply { setShowBadge(false) }
            manager.createNotificationChannel(channel)
        }

        /** The launcher icon as a bitmap for the card; null if it cannot be drawn. */
        private fun appIcon(context: Context): android.graphics.Bitmap? = runCatching {
            val drawable = context.getDrawable(R.mipmap.ic_launcher) ?: return null
            val size = (128 * context.resources.displayMetrics.density).toInt().coerceIn(96, 256)
            val bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bitmap)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
            bitmap
        }.getOrNull()

        internal fun build(context: Context): Notification {
            val tap = PendingIntent.getActivity(context, 0, DeepLink.home(context), PendingIntent.FLAG_IMMUTABLE)
            return Notification.Builder(context, CHANNEL_ID)
                .setContentTitle(Strings.get(R.string.readyservice_title))
                .setContentText(Strings.get(R.string.readyservice_text))
                // The app's own icon: its monochrome disc and half-mic in the
                // status bar, as Android requires of a small icon, and the
                // launcher icon in the card.
                .setSmallIcon(R.drawable.ic_tile)
                .apply { appIcon(context)?.let { setLargeIcon(it) } }
                .setContentIntent(tap)
                .setOngoing(true)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_SERVICE)
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                .build()
        }
    }
}
