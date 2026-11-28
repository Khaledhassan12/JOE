package com.khaledhassan.joseph.diag.ops

import android.content.Context
import android.content.Intent
import com.khaledhassan.joseph.capture.CaptureDaemon
import com.khaledhassan.joseph.capture.LastCallReport
import com.khaledhassan.joseph.ui.appVersion

// What Copy a report on Diagnostics copies (LastCallReport).
internal object CallReportOp : DiagOp {
    override suspend fun run(appContext: Context, intent: Intent) {
        val recorder = CaptureDaemon.callReport(appContext)
        report(appContext, "callreport", LastCallReport.text(appContext, appVersion(appContext), recorder))
    }
}
