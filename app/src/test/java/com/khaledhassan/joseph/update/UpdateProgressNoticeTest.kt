package com.khaledhassan.joseph.update

import android.app.Notification
import android.app.NotificationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** The notification a minimized download lives in: its progress, its Cancel
 *  button, and how it ends. */
@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36])
class UpdateProgressNoticeTest {

    private val context = RuntimeEnvironment.getApplication()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val release = Release("1.12.0", 11200, "Joseph 1.12.0", "", 0L, "https://example.invalid/r", "https://example.invalid/a.apk", 100L)

    private fun posted(): Notification? = shadowOf(manager).allNotifications.firstOrNull()

    @Test fun progressShowsThePercentAndACancelButton() {
        UpdateProgressNotice.running(context, release, UpdateDownload.State(UpdateDownload.Status.RUNNING, 42, 100))
        val n = posted()
        assertNotNull(n)
        assertEquals("Downloading Joseph 1.12.0", n!!.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals(100, n.extras.getInt(Notification.EXTRA_PROGRESS_MAX))
        assertEquals(42, n.extras.getInt(Notification.EXTRA_PROGRESS))
        assertEquals(false, n.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE))
        assertEquals(1, n.actions.size)
        assertEquals("Cancel", n.actions[0].title.toString())
        assertTrue(n.flags and Notification.FLAG_ONGOING_EVENT != 0)
    }

    @Test fun noNumberYetIsABarWithNoEnd() {
        UpdateProgressNotice.running(context, release, null)
        assertEquals(true, posted()!!.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE))
    }

    @Test fun doneIsATapToInstallWithNoCancel() {
        UpdateProgressNotice.running(context, release, UpdateDownload.State(UpdateDownload.Status.RUNNING, 99, 100))
        UpdateProgressNotice.done(context, release)
        val all = shadowOf(manager).allNotifications
        assertEquals(1, all.size)
        assertEquals("Joseph 1.12.0 is downloaded", all[0].extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertTrue(all[0].actions == null || all[0].actions.isEmpty())
    }

    @Test fun cancelRemovesTheNotice() {
        UpdateProgressNotice.running(context, release, null)
        UpdateProgressNotice.cancel(context)
        assertNull(posted())
    }

    @Test fun thePercentIsClamped() {
        assertEquals(0, UpdateProgressNotice.percent(null))
        assertEquals(100, UpdateProgressNotice.percent(UpdateDownload.State(UpdateDownload.Status.RUNNING, 500, 100)))
    }
}
