package com.khaledhassan.joseph.diag.ops

import android.content.Context
import android.content.Intent
import com.khaledhassan.joseph.adb.AdbTransport

internal object StatusOp : DiagOp {
    override suspend fun run(appContext: Context, intent: Intent) {
        report(
            appContext, "status",
            if (AdbTransport.isConnected) "connected" else "not connected",
        )
    }
}
