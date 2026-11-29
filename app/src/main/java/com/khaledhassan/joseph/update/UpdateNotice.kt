package com.khaledhassan.joseph.update

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.graphics.drawable.Icon
import com.khaledhassan.joseph.DeepLink
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings

/**
 * The notification a new release arrives with: the app's icon, Joseph's name
 * with the new version number, and the first of what the release says - in the
 * language the app is set to, as everything else is.
 *
 * ONE PER VERSION. [UpdateCheck] posts it only for a version it has not posted
 * before, so a background look every fifteen minutes does not put the same notice in
 * the shade again; the tap opens Settings with the update sheet up
 * (DeepLink.Kind.UPDATE), which is where the install happens.
 *
 * A CHANNEL OF ITS OWN, so Android's settings can turn these off without
 * turning off the after-call notices, and so the app can say what they are.
 */
internal object UpdateNotice {

    private const val CHANNEL = "jemrec.updates.v1"
    private const val NOTIFICATION_ID = 3600
    private const val REQUEST = 3600

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        runCatching {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL,
                    Strings.get(R.string.update_channel),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = Strings.get(R.string.update_channel_description)
                },
            )
        }
    }

    fun show(context: Context, release: Release) {
        ensureChannel(context)
        val title = Strings.get(R.string.update_notification_title, release.versionName)
        val text = release.noticeText(Strings.isArabic()).ifBlank { Strings.get(R.string.update_notification_text) }
        val builder = Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            // The app's own icon, as the feature asks: the picture in the shade
            // is Joseph's.
            .setLargeIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open(context))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            // What the version is is not a secret; what the release says is
            // for whoever unlocked the phone.
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(
                Notification.Builder(context, CHANNEL)
                    .setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle(title)
                    .setContentText(Strings.get(R.string.update_notification_public))
                    .build(),
            )
            .setCategory(Notification.CATEGORY_RECOMMENDATION)
        runCatching { context.getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, builder.build()) }
            .onFailure { android.util.Log.w("JemRec", "update: the notice was refused - ${it.javaClass.simpleName}") }
    }

    fun cancel(context: Context) {
        runCatching { context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID) }
    }

    private fun open(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            REQUEST,
            DeepLink.intent(context, DeepLink.Kind.UPDATE).setIdentifier("update"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
