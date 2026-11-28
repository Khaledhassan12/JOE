package com.khaledhassan.joseph.diag.ops

import android.content.Context
import android.content.Intent
import com.khaledhassan.joseph.adb.AdbTransport

internal object ExecOp : DiagOp {
    override suspend fun run(appContext: Context, intent: Intent) {
        val cmd = intent.getStringExtra("cmd").orEmpty()
        report(
            appContext, "exec",
            AdbTransport.exec(cmd).fold({ it }, { "exec failed: ${it.message}" }),
        )
    }
}
