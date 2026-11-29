package com.khaledhassan.joseph.update

import android.content.Context
import android.os.Environment
import android.util.Log
import java.io.File

/**
 * The APK on its way down, and where it waits.
 *
 * JOSEPH'S OWN DOWNLOAD (UpdateFetch), not Android's DownloadManager. That
 * system downloader failed on a real phone without saying why, so the update
 * could not be installed from the app. Here the download runs on a thread of
 * our own, the progress is read from it directly, and a failure is one of a
 * few named reasons (Failure) that the sheet words in plain language.
 *
 * THE BYTES ARE KEPT. The file is written as joseph-<code>.apk.part and only
 * renamed to joseph-<code>.apk when it has exactly the size GitHub gave. If
 * the connection drops it retries a few times by itself, resuming; if the
 * phone is restarted or Joseph is killed, the next Install Joseph carries on
 * from the part file instead of starting again.
 *
 * IN THE APP'S OWN FOLDER, under Download/updates in the app's external files
 * dir, matched by res/xml/file_paths.xml, which is what lets the installer
 * read the file (RecordingsFileProvider). Nothing else on the phone can read
 * or delete it, and Android removes it with the app.
 *
 * KEPT UNTIL INSTALLED. Nothing here deletes a finished download. The file
 * goes when the version it holds is the version running (UpdateInstall.tidyUp)
 * or when the user cancels.
 */
object UpdateDownload {

    const val APK_MIME = "application/vnd.android.package-archive"

    /** The folder under the app's external files dir. */
    private const val DIR = "updates"

    /** A download's state, as the sheet draws it. */
    enum class Status { RUNNING, PAUSED, DONE, FAILED }

    /** Why a download ended without a file. The sheet words each in plain language. */
    enum class Failure {
        /** The connection dropped or never came. */
        NETWORK,
        /** The server answered, but not with the file. */
        SERVER,
        /** Joseph could not write the file: no room, or the folder is closed. */
        STORAGE,
        /** The file ended before its full size. */
        INCOMPLETE,
        /** Anything else. */
        UNKNOWN,
    }

    data class State(
        val status: Status,
        val done: Long,
        val total: Long,
        /** Set when [status] is FAILED. */
        val failure: Failure? = null,
    ) {
        /** 0 until the total is known. */
        val fraction: Float get() = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
        val finished: Boolean get() = status == Status.DONE
        val running: Boolean get() = status == Status.RUNNING || status == Status.PAUSED
    }

    /** One download in this process. Written by its thread, read by the sheet. */
    private class Job(val code: Int) {
        @Volatile var status = Status.RUNNING
        @Volatile var done = 0L
        @Volatile var total = 0L
        @Volatile var failure: Failure? = null
        @Volatile var cancelled = false
    }

    @Volatile
    private var job: Job? = null

    /** Tries after a dropped connection before the sheet is told it failed. */
    private const val RETRIES = 4

    /** Where the APK for [versionCode] is, or will be. */
    fun file(context: Context, versionCode: Int): File =
        File(folder(context), "joseph-$versionCode.apk")

    private fun part(context: Context, versionCode: Int): File =
        File(folder(context), "joseph-$versionCode.apk.part")

    private fun folder(context: Context): File =
        File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), DIR)

    /**
     * Starts the download for [release], or carries on the one already going.
     *
     * Null only when the release has no APK to fetch. Every other failure
     * shows up as a FAILED state with its reason, never as a silent null.
     */
    fun start(context: Context, release: Release): Long? {
        val url = release.apkUrl ?: return null
        val code = release.versionCode
        if (whole(context, release)) return code.toLong()
        synchronized(this) {
            val current = job
            if (current != null && current.code == code && current.status.let { it == Status.RUNNING || it == Status.PAUSED }) {
                return code.toLong()
            }
            current?.cancelled = true
            val mine = Job(code).also { it.total = release.apkSize }
            job = mine
            UpdateStore.download(context, code.toLong(), code)
            val app = context.applicationContext
            Thread({ run(app, mine, url, release) }, "joseph-update-download").apply {
                isDaemon = true
                start()
            }
        }
        return code.toLong()
    }

    private fun run(context: Context, mine: Job, url: String, release: Release) {
        try {
            val dir = folder(context)
            if (!dir.isDirectory && !dir.mkdirs() && !dir.isDirectory) {
                finish(mine, Failure.STORAGE)
                return
            }
            val part = part(context, mine.code)
            var attempt = 0
            while (true) {
                try {
                    val finished = UpdateFetch.run(
                        url, part, release.apkSize, { mine.cancelled },
                        { done, total ->
                            mine.done = done
                            if (total > 0) mine.total = total
                        },
                    )
                    if (!finished) return
                    break
                } catch (e: UpdateFetch.Failed) {
                    Log.w("JemRec", "update: the download stopped - ${e.failure}")
                    val retry = (e.failure == Failure.NETWORK || e.failure == Failure.INCOMPLETE) && attempt < RETRIES
                    if (!retry) {
                        finish(mine, e.failure)
                        return
                    }
                    attempt++
                    // Waiting for the connection: the sheet says so, and the
                    // bytes already fetched are kept for the next request.
                    mine.status = Status.PAUSED
                    var waited = 0
                    while (waited < attempt * 2000 && !mine.cancelled) {
                        Thread.sleep(250)
                        waited += 250
                    }
                    if (mine.cancelled) return
                    mine.status = Status.RUNNING
                }
            }
            if (mine.cancelled) return
            val target = file(context, mine.code)
            target.delete()
            val moved = part.renameTo(target) || runCatching {
                part.copyTo(target, overwrite = true)
                part.delete()
                true
            }.getOrDefault(false)
            if (!moved) {
                finish(mine, Failure.STORAGE)
                return
            }
            mine.done = target.length()
            mine.total = target.length()
            mine.status = Status.DONE
        } catch (e: InterruptedException) {
            finish(mine, Failure.UNKNOWN)
        } catch (e: Throwable) {
            Log.w("JemRec", "update: the download failed - ${e.javaClass.simpleName}")
            finish(mine, Failure.UNKNOWN)
        }
    }

    private fun finish(mine: Job, failure: Failure) {
        mine.failure = failure
        mine.status = Status.FAILED
    }

    /**
     * Where the download for [release] stands, or null when none is going in
     * this process (never started, cancelled, or Joseph was restarted: the
     * next Install Joseph carries on from the part file).
     */
    fun state(context: Context, release: Release): State? {
        if (whole(context, release)) {
            return State(Status.DONE, release.apkSize, release.apkSize)
        }
        val current = job?.takeIf { it.code == release.versionCode && !it.cancelled } ?: return null
        val total = if (current.total > 0) current.total else release.apkSize
        return State(current.status, current.done, total, current.failure)
    }

    /** Whether the APK for [release] is already here and whole. */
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
        job?.cancelled = true
        job = null
        UpdateStore.forgetDownload(context)
        sweep(context, installed = Int.MAX_VALUE)
    }

    /** The user stopped the download: it stops, the bytes fetched so far go,
     *  and the next Install Joseph starts clean. */
    fun cancel(context: Context) {
        val code = UpdateStore.downloadCode(context)
        job?.cancelled = true
        job = null
        UpdateStore.forgetDownload(context)
        if (code != 0) {
            runCatching { part(context, code).delete() }
            runCatching { file(context, code).delete() }
        }
    }

    /** Every APK (or part of one) here that is not newer than [installed]
     *  goes: a download for a version this phone has moved past, or the one
     *  it just installed. */
    fun sweep(context: Context, installed: Int) {
        folder(context).listFiles()?.forEach { file ->
            val code = file.name.removePrefix("joseph-").removeSuffix(".part").removeSuffix(".apk").toIntOrNull()
                ?: return@forEach
            if (code <= installed) runCatching { file.delete() }
        }
    }
}
