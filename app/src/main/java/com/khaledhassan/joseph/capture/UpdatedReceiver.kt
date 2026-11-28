package com.khaledhassan.joseph.capture

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.khaledhassan.joseph.recorder.RecorderLifecycle
import com.khaledhassan.joseph.recorder.Trigger

/**
 * Joseph was updated in place: look after the recorder again without anyone
 * opening the app.
 *
 * The update replaces the app's code and ends its process. The recorder
 * itself (the daemon, a shell process) is not the app's and goes on, but what
 * the app armed to keep it alive was armed by the process that has just been
 * ended. MY_PACKAGE_REPLACED is sent to the updated app alone; the answer is
 * the one BootReceiver gives to a boot - the keep-alive, the USB watch and the
 * Wi-Fi watch armed again, and a kick - gated the same way (set up, whatever
 * the switch says). Settings, the ADB identity and the setup state are the
 * app's own files and preferences, which an update in place keeps; none of
 * that is touched here.
 *
 * Not measured on a phone: this was written from Android's documented
 * broadcast and the app's own boot path, and is held in CI by the trigger
 * table (TriggersTest) and the component list (FrozenNamesTest).
 */
class UpdatedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (!RecorderLifecycle.goes(context, Trigger.UPDATED)) {
            Log.i(TAG, "updated: Joseph is not set up, nothing to keep alive")
            return
        }
        Log.i(TAG, "updated: arming the keep-alive job for the new version")
        RecorderLifecycle.arm(context, Trigger.UPDATED)
    }

    private companion object {
        const val TAG = "JemRec"
    }
}
