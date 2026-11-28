package com.khaledhassan.joseph.system

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings

/**
 * Whether Joseph is on Android's battery-optimisation allowlist, and the way
 * to ask for it.
 *
 * Android's word: an app on the allowlist is left out of Doze and App Standby
 * restrictions (developer.android.com, "Support for other use cases"). For
 * Joseph that is the difference between its keep-alive jobs and their network
 * running when the phone is idle and locked, and being held back until the
 * app is opened (docs/ARCHITECTURE.md, Stopped in the background). It does not
 * lift a maker's own app killer, or the user's Battery setting Restricted
 * (BatteryHealth); those stay the user's to change.
 *
 * The user decides: the system's own dialog asks, one tap, and nothing is
 * changed without it.
 */
object BatteryExemption {

    /** Null when Android cannot say. */
    fun granted(context: Context): Boolean? = runCatching {
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
    }.getOrNull()

    /** Whether home says so: known to be off the allowlist, while Joseph is
     *  on - off, nothing it records is held back. Home is only reached set up. */
    fun notice(granted: Boolean?, on: Boolean): Boolean = granted == false && on

    /** The system's dialog for Joseph alone; where a phone has none, the
     *  list of apps it opens onto.
     *
     *  Lint's BatteryLife check holds this request to Google Play's content
     *  policy. Joseph is not on Play: it comes from this project's GitHub
     *  Releases and F-Droid (README, docs/DEVELOPMENT.md), neither of which has
     *  that policy, and without the allowlist its keep-alive is held back
     *  while the phone is idle, so a recording can be left uncollected. */
    @SuppressLint("BatteryLife")
    fun ask(context: Context) {
        val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val list = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(direct) }.onFailure { runCatching { context.startActivity(list) } }
    }
}
