package com.khaledhassan.joseph.update

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider

/**
 * Handing the downloaded APK to Android's own installer, and clearing up after
 * it.
 *
 * ANDROID INSTALLS IT, NOT THE APP. The APK goes to the system package
 * installer through a content URI this app grants for that one file, and the
 * user confirms the install there - the screen every Android app shows for an
 * update of itself. Joseph never writes to another app's files, never asks for
 * the install-packages permission that would let it install silently, and the
 * phone's own checks (the signature, the versionCode) decide whether it goes
 * on. That is what keeps an update from being a way to replace the app with
 * something else.
 *
 * SAME KEY OR NOTHING. Android installs an APK over this app only when it is
 * signed with the same certificate. A release built by the release workflow
 * carries that signature; the debug build from the Actions tab does not, and
 * Android refuses it - correctly, and with its own words on screen. The sheet
 * cannot know which key the running app was signed with, so this is not
 * checked here; it is written down for whoever publishes.
 *
 * THE APK IS DELETED AFTER THE INSTALL, NOT BEFORE. The file stays until the
 * version it holds is the version running (tidyUp, at the next process start),
 * so a download that is never installed is never lost, and one that is leaves
 * nothing behind.
 */
internal object UpdateInstall {

    /** Android's permission for installing packages, per app: "install unknown
     *  apps". Off until the user turns it on for Joseph. */
    fun allowed(context: Context): Boolean =
        runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)

    /** Android's page for that switch, for this app. */
    fun askToAllow(context: Context) {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            Log.w("JemRec", "update: no page for install sources - ${it.javaClass.simpleName}")
        }
    }

    /**
     * Opens the system installer on the downloaded APK. Fails when the file is
     * not there - a download removed by a cleaner, say - so the sheet can say
     * so and offer the download again rather than a tap that does nothing.
     */
    fun install(context: Context, release: Release): Result<Unit> {
        val file = UpdateDownload.apk(context, release)
            ?: return Result.failure(IllegalStateException("the update is not downloaded"))
        val uri = runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.recordings", file)
        }.getOrElse { return Result.failure(it) }
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, UpdateDownload.APK_MIME)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }
            .onFailure { Log.w("JemRec", "update: the installer did not open - ${it.javaClass.simpleName}") }
    }

    /**
     * Called once at every start of the process. If the version that was
     * downloaded is the version now running, the install landed: the APK has
     * done its job and goes, and the release is forgotten so the sheet says
     * what is true. Any APK older than the running version goes with it.
     */
    fun tidyUp(context: Context) {
        val installed = UpdateCheck.installedCode(context)
        if (installed <= 0) return
        val downloaded = UpdateStore.downloadCode(context)
        if (downloaded != 0 && installed >= downloaded) {
            UpdateDownload.delete(context)
            UpdateStore.forget(context)
            UpdateStore.told(context, installed)
            UpdateNotice.cancel(context)
        }
        UpdateDownload.sweep(context, installed)
        // A progress notice with no download behind it is not kept.
        if (UpdateStore.downloadId(context) == 0L) UpdateProgressNotice.cancel(context)
    }
}
