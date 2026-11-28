package com.khaledhassan.joseph.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * The look for a newer release that happens without the app being open.
 *
 * WHY WORKMANAGER. The feature asks for the check to happen while Joseph is in
 * the background, "because the app runs in the background a lot anyway" - and
 * the way that is true here is WorkManager: the job survives a reboot, runs
 * when Android decides the phone may wake for it, and needs no service and no
 * process of its own. The recorder's keep-alive is the same machinery
 * (RecorderKeepAlive), and the names WorkManager stores are held by
 * FrozenNamesTest.
 *
 * ONLY WHILE ONLINE, as the feature asks: the job carries a network
 * constraint, so Android runs it when there is a connection and holds it
 * otherwise - no wake-up that would only fail.
 *
 * SIX HOURLY, AND NEVER MORE OFTEN THAN ANDROID ALLOWS. WorkManager's floor is
 * fifteen minutes; six hours is what a release needs. Opening the app does not
 * reset the clock (KEEP), and the app's own check on the sheet is separate.
 */
class UpdateCheckWorker(
    context: Context,
    params: WorkerParameters,
) : Worker(context, params) {

    override fun doWork(): Result {
        val app = applicationContext
        // Switched off between the job being scheduled and it running: it
        // goes quietly, and the next arm puts it back when it is on again.
        if (!UpdateStore.automatic(app)) return Result.success()
        return if (UpdateCheck.run(app, notify = true).isSuccess) Result.success() else Result.retry()
    }

    companion object {

        /** One job, however many times this is called: the name is what
         *  makes it unique. */
        private const val WORK = "jemrec.update.check"

        /** Called at every start of the process, and when the switch is turned
         *  back on. Idempotent: KEEP leaves a job already scheduled alone, so
         *  the six hours are not reset by opening the app. */
        fun arm(context: Context) {
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(UpdateCheck.EVERY_HOURS, TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
                )
                .build()
            runCatching {
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
            }.onFailure { android.util.Log.w("JemRec", "update: the check was not scheduled - ${it.javaClass.simpleName}") }
        }

        /** The switch turned off: no more background looks, and the queued one
         *  goes with them. */
        fun disarm(context: Context) {
            runCatching { WorkManager.getInstance(context).cancelUniqueWork(WORK) }
        }
    }
}
