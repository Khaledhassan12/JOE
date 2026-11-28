package com.khaledhassan.joseph.update

import android.content.Context

/**
 * One look for a newer release, and what the app does with the answer.
 *
 * THE SAME PATH FOR BOTH KINDS OF LOOK. The background worker asks when the
 * phone is online, and the sheet asks when its row is tapped; both come here,
 * so the stored release, the notification and the "already told" mark cannot
 * disagree with each other. Only [notify] differs: a look the user just asked
 * for puts the answer on the screen they are reading, and a notification about
 * it would be noise.
 *
 * Blocking on purpose - HttpURLConnection is - and called from a worker's
 * thread or from IO. See UpdateSource.
 */
internal object UpdateCheck {

    /** How often the background worker asks. Six hours: a release is news for
     *  days, and each look is one small request. */
    const val EVERY_HOURS = 6L

    /** How stale a look may be before a look asked for from the app counts as
     *  the same answer again. */
    const val FRESH_MS = 60L * 60 * 1000

    /** This app's versionCode, as Android installed it; 0 if it cannot say. */
    fun installedCode(context: Context): Int = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode.toInt()
    }.getOrDefault(0)

    fun installedName(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull().orEmpty()

    /** Whether the last answer is old enough to be worth asking again. */
    fun due(context: Context): Boolean =
        System.currentTimeMillis() - UpdateStore.checkedAt(context) >= FRESH_MS

    /**
     * Asks GitHub what the newest release is, and stores the answer.
     *
     * A newer release: stored, and announced once ([notify] and not told
     * before). Nothing newer, or no releases at all: what was stored is
     * forgotten and the notification taken down - a version installed by hand
     * must stop being offered by the app that now runs it.
     *
     * A failed look changes nothing that was stored: the phone may simply be
     * offline, and an answer from an hour ago is better than an empty sheet.
     */
    fun run(context: Context, notify: Boolean): Result<Release?> {
        val installed = installedCode(context)
        val answer = UpdateSource.newest(installed)
        answer.onSuccess { release ->
            UpdateStore.checked(context, System.currentTimeMillis())
            if (release == null) {
                UpdateStore.forget(context)
                UpdateNotice.cancel(context)
            } else {
                UpdateStore.save(context, release)
                if (notify && UpdateStore.told(context) < release.versionCode) {
                    UpdateNotice.show(context, release)
                    UpdateStore.told(context, release.versionCode)
                }
            }
        }
        return answer
    }
}
