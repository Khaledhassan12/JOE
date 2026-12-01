package com.khaledhassan.joseph.update

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * The update notice that comes back.
 *
 * WHAT THE USER ASKED FOR (2026-12-01). The notice about a new version should
 * not go away for good when it is swiped off the shade: until the update is
 * actually installed it comes back, at waits that are never the same twice -
 * one minute, then fifteen, then thirty-five, then an hour and a half, then
 * two minutes - so it reads as a phone that keeps reminding rather than a
 * timer. From the second one on, the line under the title changes each time,
 * from a set of many, so the notice is read rather than swiped past.
 *
 * WHY A JOB OF ITS OWN, AND NOT THE CHECK. The check every fifteen minutes
 * ([UpdateCheckWorker]) is WorkManager's floor for a periodic job, and the
 * user asked for a minute among the waits. A one-time job may be delayed by
 * less, so each notice arms the next one at a wait of its own. Nothing here
 * touches the network: the release is already stored ([UpdateStore]), so a
 * notice costs a few milliseconds of work and no radio - which is what makes
 * a one-minute wait affordable on a battery.
 *
 * ANDROID'S OWN LIMITS, said plainly. Doze and an OEM's battery saver may hold
 * a job back, so a one-minute wait can arrive minutes late on a sleeping
 * phone; and a user who silences the Updates channel silences all of these,
 * which is the one switch that should stop them. Neither is something the app
 * can overrule, and neither is a reason not to try: the waits that matter are
 * the long ones, and those land.
 *
 * IT STOPS BY ITSELF. No newer release stored (installed by hand, or GitHub
 * says up to date), checks switched off, or the version installed: the chain
 * ends and its marks are cleared. A phone that has updated never hears of it
 * again.
 */
class UpdateNudgeWorker(
    context: Context,
    params: WorkerParameters,
) : Worker(context, params) {

    override fun doWork(): Result {
        val app = applicationContext
        if (!UpdateStore.automatic(app)) return Result.success()
        val release = UpdateStore.saved(app, UpdateCheck.installedCode(app))
        if (release == null) {
            UpdateNudge.stop(app)
            return Result.success()
        }
        UpdateNotice.showNudge(app, release)
        UpdateNudge.scheduleNext(app)
        return Result.success()
    }
}

internal object UpdateNudge {

    /** One chain, however many times it is armed: the name is what makes it
     *  unique, and REPLACE keeps a single notice waiting rather than a queue
     *  of them. */
    private const val WORK = "jemrec.update.nudge"

    /**
     * The waits, in minutes: a minute, a couple, a few, then a quarter of an
     * hour, then half an hour and up. Short ones early so the notice is felt
     * while the phone is in the hand; long ones after, so a phone left alone
     * is not woken every minute for a whole day. Picked at random, never the
     * same twice running, so no two users - and no two hours - see the same
     * rhythm.
     */
    private val WAITS = intArrayOf(1, 2, 3, 5, 8, 12, 15, 22, 35, 48, 65, 90, 120, 180)

    /** Arms the next notice, at a wait of its own. */
    fun scheduleNext(context: Context) {
        val wait = nextWait(context)
        UpdateStore.nudgeAt(context, System.currentTimeMillis() + wait * 60_000L)
        val request = OneTimeWorkRequestBuilder<UpdateNudgeWorker>()
            .setInitialDelay(wait.toLong(), TimeUnit.MINUTES)
            .build()
        runCatching {
            WorkManager.getInstance(context).enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, request)
        }.onFailure {
            android.util.Log.w("JemRec", "update: the next notice was not scheduled - ${it.javaClass.simpleName}")
        }
    }

    private fun nextWait(context: Context): Int {
        val last = UpdateStore.nudgeWaited(context)
        var pick = WAITS[Random.nextInt(WAITS.size)]
        while (WAITS.size > 1 && pick == last) pick = WAITS[Random.nextInt(WAITS.size)]
        UpdateStore.nudgeWaited(context, pick)
        return pick
    }

    /** How late a notice may be before the chain is taken to be gone: a force
     *  stop clears WorkManager's jobs without clearing what is stored, so the
     *  next check sees a notice that should have come and did not, and arms
     *  the chain again. Doze can hold a job back for longer than this, and the
     *  cost of being wrong is one more notice, not a missed update. */
    const val LOST_MS = 10L * 60 * 1000

    /** Whether there is no chain, or the one recorded should have fired and
     *  did not. */
    fun missing(context: Context): Boolean {
        val at = UpdateStore.nudgeAt(context)
        return at == 0L || System.currentTimeMillis() - at > LOST_MS
    }

    /** The update is installed, or nothing newer is on offer: no more
     *  notices, and nothing kept about them. */
    fun stop(context: Context) {
        runCatching { WorkManager.getInstance(context).cancelUniqueWork(WORK) }
        UpdateStore.forgetNudge(context)
    }
}
