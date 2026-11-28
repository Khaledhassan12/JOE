package com.khaledhassan.joseph.update

import android.app.DownloadManager
import android.content.Context
import androidx.core.net.toUri
import android.os.Environment
import android.util.Log
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings
import java.io.File

/**
 * The APK on its way down, and where it waits.
 *
 * DOWNLOADMANAGER, NOT A SOCKET OF OUR OWN. It is the system's downloader: it
 * keeps the bytes already fetched when the phone is turned off, when Joseph's
 * process is killed, and when the network drops, and carries on from there -
 * which is the whole of "the user must not download it again from the start"
 * (the feature's fifth point). It also retries, respects the network the user
 * allows downloads on, and needs no permission of its own.
 *
 * IN THE APP'S OWN FOLDER. Destination is the app's external files dir, under
 * Download/updates, so the file is Joseph's alone: nothing else on the phone
 * can read or delete it, Android removes it with the app, and it is not in the
 * Downloads folder where it would look like something the user asked for. That
 * is also what lets its notification be hidden - DownloadManager only allows
 * that for app-specific destinations - because the sheet shows the progress
 * instead.
 *
 * KEPT UNTIL INSTALLED. Nothing here deletes a finished download. The file
 * goes when the version it holds is the version running (UpdateInstall.tidyUp)
 * or when the user starts a download for a different one.
 */
object UpdateDownload {

    const val APK_MIME = "application/vnd.android.package-archive"

    /** The folder under the app's external files dir, matched by
     *  res/xml/file_paths.xml, which is what lets the installer read the file
     *  (RecordingsFileProvider). */
    private const val DIR = "updates"

    /** A download's state, as the sheet draws it. */
    enum class Status { RUNNING, PAUSED, DONE, FAILED }

    data class State(val status: Status, val done: Long, val total: Long) {
        /** 0 until the total is known, as DownloadManager reports it at first. */
        val fraction: Float get() = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
        val finished: Boolean get() = status == Status.DONE
        val running: Boolean get() = status == Status.RUNNING || status == Status.PAUSED
    }

    /** Where the APK for [versionCode] is, or will be. */
    fun file(context: Context, versionCode: Int): File =
        File(File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), DIR), "joseph-$versionCode.apk")

    /**
     * Starts the download for [release], or carries on the one already going.
     *
     * Null when the release has no APK to fetch, or when Android refuses the
     * request. A download that is already running is not enqueued twice: its
     * id is returned, which is what keeps the bytes already fetched.
     */
    fun start(context: Context, release: Release): Long? {
        val url = release.apkUrl ?: return null
        if (whole(context, release)) return UpdateStore.downloadId(context).takeIf { it != 0L }
        val known = UpdateStore.downloadId(context)
        if (known != 0L) {
            if (state(context, release)?.running == true) return known
            // Its record is finished or failed: it is in the way of the same
            // destination, so it goes first.
            runCatching { manager(context).remove(known) }
            UpdateStore.forgetDownload(context)
        }
        // A part file from a record Android no longer has: DownloadManager
        // would start over, and it refuses a destination it cannot clear.
        file(context, release.versionCode).takeIf { it.exists() && !whole(context, release) }?.delete()

        val request = DownloadManager.Request(url.toUri())
            .setTitle(Strings.get(R.string.update_download_title, release.versionName))
            .setDescription(Strings.get(R.string.update_download_description))
            .setMimeType(APK_MIME)
            // The sheet is the progress the user sees, not the shade.
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_HIDDEN)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "$DIR/joseph-${release.versionCode}.apk")
            // A download the user asked for, on whatever network the phone
            // has: he tapped Install Joseph, and waiting for Wi-Fi would look
            // like nothing happened.
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)

        val id = runCatching { manager(context).enqueue(request) }.getOrElse {
            Log.w("JemRec", "update: the download was refused - ${it.javaClass.simpleName}")
            return null
        }
        UpdateStore.download(context, id, release.versionCode)
        return id
    }

    /**
     * Where the download for [release] stands, or null when none was started -
     * or when Android no longer has the record and only a part file is left,
     * which is a download to start again.
     */
    fun state(context: Context, release: Release): State? {
        if (whole(context, release)) {
            return State(Status.DONE, release.apkSize, release.apkSize)
        }
        val id = UpdateStore.downloadId(context)
        if (id == 0L) return null
        val cursor = runCatching {
            manager(context).query(DownloadManager.Query().setFilterById(id))
        }.getOrNull() ?: return null
        cursor.use {
            if (!it.moveToFirst()) return null
            val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val done = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val reported = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val total = if (reported > 0) reported else release.apkSize
            return when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> State(Status.DONE, total, total)
                DownloadManager.STATUS_PAUSED -> State(Status.PAUSED, done, total)
                DownloadManager.STATUS_FAILED -> State(Status.FAILED, done, total)
                else -> State(Status.RUNNING, done, total)
            }
        }
    }

    /** Whether the APK for [release] is already here and whole - a finished
     *  download, or one whose record Android dropped after it completed. */
    fun whole(context: Context, release: Release): Boolean {
        val file = file(context, release.versionCode)
        if (!file.isFile) return false
        // A release whose asset size GitHub did not give: any file there is
        // taken as the whole of it.
        return release.apkSize <= 0 || file.length() == release.apkSize
    }

    /** The APK for [release], once it is here. */
    fun apk(context: Context, release: Release): File? = file(context, release.versionCode).takeIf { it.isFile }

    /** The APK is installed, or no longer wanted: it goes, and so does its
     *  record. This is the only place a downloaded update is deleted. */
    fun delete(context: Context) {
        val id = UpdateStore.downloadId(context)
        if (id != 0L) runCatching { manager(context).remove(id) }
        UpdateStore.forgetDownload(context)
        sweep(context, installed = Int.MAX_VALUE)
    }

    /** The user stopped the download: the system's record goes, the bytes
     *  fetched so far go, and the next Install Joseph starts clean. */
    fun cancel(context: Context) {
        val id = UpdateStore.downloadId(context)
        val code = UpdateStore.downloadCode(context)
        if (id != 0L) runCatching { manager(context).remove(id) }
        UpdateStore.forgetDownload(context)
        if (code != 0) runCatching { file(context, code).delete() }
    }

    /** Every APK here that is not newer than [installed] goes: a download for
     *  a version this phone has moved past, or the one it just installed. */
    fun sweep(context: Context, installed: Int) {
        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), DIR)
        dir.listFiles()?.forEach { file ->
            val code = file.name.removePrefix("joseph-").removeSuffix(".apk").toIntOrNull() ?: return@forEach
            if (code <= installed) runCatching { file.delete() }
        }
    }

    private fun manager(context: Context): DownloadManager = context.getSystemService(DownloadManager::class.java)
}
