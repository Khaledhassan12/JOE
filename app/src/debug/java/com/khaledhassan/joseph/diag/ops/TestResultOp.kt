package com.khaledhassan.joseph.diag.ops

import android.content.Context
import android.content.Intent

internal object TestResultOp : DiagOp {
    override suspend fun run(appContext: Context, intent: Intent) {
        report(
            appContext, "testresult",
            "${com.khaledhassan.joseph.capture.CaptureDaemon.testResult(appContext)}",
        )
    }
}
