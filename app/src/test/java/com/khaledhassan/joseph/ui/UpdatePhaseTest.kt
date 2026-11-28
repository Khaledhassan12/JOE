package com.khaledhassan.joseph.ui

import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.update.UpdateDownload
import com.khaledhassan.joseph.update.UpdateDownload.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The six states of the download in the Check Updates sheet - idle,
 * downloading, minimized, cancelled, done, error - as a plain function of the
 * state, and what each one allows: only DOWNLOADING holds the sheet open and
 * the button off.
 */
class UpdatePhaseTest {

    private fun state(status: Status, done: Long = 0, total: Long = 100) = UpdateDownload.State(status, done, total)

    @Test fun nothingStartedIsIdleAndFree() {
        val ui = UpdateUi()
        assertEquals(UpdatePhase.IDLE, ui.phase)
        assertFalse(ui.locked)
    }

    @Test fun theTapAloneLocksBeforeTheSystemAnswers() {
        val ui = UpdateUi(starting = true)
        assertEquals(UpdatePhase.DOWNLOADING, ui.phase)
        assertTrue(ui.locked)
    }

    @Test fun aRunningOrPausedDownloadLocks() {
        assertEquals(UpdatePhase.DOWNLOADING, UpdateUi(download = state(Status.RUNNING, 10)).phase)
        assertTrue(UpdateUi(download = state(Status.PAUSED, 10)).locked)
    }

    @Test fun minimizedIsNotLockedBecauseTheSheetIsGone() {
        val ui = UpdateUi(download = state(Status.RUNNING, 10), minimized = true)
        assertEquals(UpdatePhase.MINIMIZED, ui.phase)
        assertFalse(ui.locked)
    }

    @Test fun minimizedWhileStartingIsMinimized() {
        assertEquals(UpdatePhase.MINIMIZED, UpdateUi(starting = true, minimized = true).phase)
    }

    @Test fun aFinishedDownloadIsDoneWhateverElseIsSet() {
        val ui = UpdateUi(download = state(Status.DONE, 100), minimized = true, cancelled = true)
        assertEquals(UpdatePhase.DONE, ui.phase)
        assertFalse(ui.locked)
    }

    @Test fun cancelledIsCancelledAndFree() {
        val ui = UpdateUi(cancelled = true)
        assertEquals(UpdatePhase.CANCELLED, ui.phase)
        assertFalse(ui.locked)
    }

    @Test fun aStoppedDownloadIsAnError() {
        assertEquals(UpdatePhase.ERROR, UpdateUi(download = state(Status.FAILED, 10)).phase)
        assertEquals(UpdatePhase.ERROR, UpdateUi(downloadFailed = true).phase)
        assertFalse(UpdateUi(downloadFailed = true).locked)
    }

    @Test fun startingAgainAfterACancelLocksAgain() {
        assertEquals(UpdatePhase.DOWNLOADING, UpdateUi(cancelled = false, starting = true).phase)
    }

    @Test fun theWordsUnderTheBarFollowTheProgress() {
        assertEquals(R.string.update_status_starting, UpdateWords.status(null))
        assertEquals(R.string.update_status_starting, UpdateWords.status(state(Status.RUNNING, 0)))
        assertEquals(R.string.update_status_early, UpdateWords.status(state(Status.RUNNING, 10)))
        assertEquals(R.string.update_status_half, UpdateWords.status(state(Status.RUNNING, 50)))
        assertEquals(R.string.update_status_late, UpdateWords.status(state(Status.RUNNING, 85)))
        assertEquals(R.string.update_status_paused, UpdateWords.status(state(Status.PAUSED, 85)))
        assertEquals(R.string.update_status_done, UpdateWords.status(state(Status.DONE, 100)))
    }
}
