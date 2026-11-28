package com.khaledhassan.joseph.diag.ops

import android.content.Context
import android.content.Intent

internal object PairNotifOp : DiagOp {
    override suspend fun run(appContext: Context, intent: Intent) {
        com.khaledhassan.joseph.setup.PairingNotification.show(appContext)
        kotlinx.coroutines.delay(1_500)
        report(appContext, "pairnotif", "pairing notification posted")
    }
}
