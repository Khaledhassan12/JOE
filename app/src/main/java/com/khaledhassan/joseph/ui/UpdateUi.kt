package com.khaledhassan.joseph.ui

import android.app.Application
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.update.Release
import com.khaledhassan.joseph.update.UpdateCheck
import com.khaledhassan.joseph.update.UpdateCheckWorker
import com.khaledhassan.joseph.update.UpdateDownload
import com.khaledhassan.joseph.update.UpdateInstall
import com.khaledhassan.joseph.update.UpdateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What Settings' Check Updates row and its sheet show, and nothing else.
 *
 * Kept beside the state it belongs to rather than spread through UiState's
 * hundred fields: the sheet draws from this one object, and a reading that
 * refreshes it cannot disturb what the sheet is in the middle of.
 */
data class UpdateUi(
    /** The version running, as Android installed it: the left side of the
     *  sheet's "from this to that". */
    val installedVersion: String = "",
    val installedCode: Int = 0,
    /** The newer release found, or null when there is none to offer. */
    val release: Release? = null,
    /** A look is in flight. */
    val checking: Boolean = false,
    /** A look has answered in this session - so "nothing newer" can be said
     *  rather than "not asked yet". */
    val answered: Boolean = false,
    /** The last look could not reach GitHub. Not the same as being up to
     *  date, and the sheet says which. */
    val failed: Boolean = false,
    /** Automatic background checks, as the switch stands. */
    val automatic: Boolean = true,
    /** The sheet is up. */
    val sheet: Boolean = false,
    /** The download's progress, once one is known. */
    val download: UpdateDownload.State? = null,
    /** Android has not been allowed to install from Joseph yet, and the sheet
     *  says what to turn on. */
    val cannotInstall: Boolean = false,
)

/** The parts of [UpdateUi] that survive a reading: prefs, and one package
 *  query. Read on IO (Reading), never on the main thread. */
internal data class SavedUpdate(
    val installedVersion: String,
    val installedCode: Int,
    val automatic: Boolean,
    val release: Release?,
)

internal fun savedUpdate(app: Application): SavedUpdate {
    val code = UpdateCheck.installedCode(app)
    return SavedUpdate(
        installedVersion = UpdateCheck.installedName(app),
        installedCode = code,
        automatic = UpdateStore.automatic(app),
        release = UpdateStore.saved(app, code),
    )
}

/**
 * Check Updates, start to finish: the look, the download, and handing the APK
 * to Android's installer.
 *
 * THE NETWORK IS NEVER ON THIS THREAD. Every call into update/ that could
 * block - GitHub, DownloadManager's query - goes out on IO, and what comes
 * back lands in the state the sheet draws. A look asked for twice (a tap, and
 * the sheet opening behind it) runs once.
 */
internal class UpdateController(
    private val app: Application,
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<UiState>,
    private val log: ActionLog,
    /** The look itself - UpdateCheck in the app, a stub in the screen tests. */
    private val checkForUpdates: (Application) -> Result<Release?>,
) {

    /** The progress loop, while a download is going and the sheet is up. */
    private var watching: Job? = null

    /** Settings' Check Updates row: the sheet, filled with what is saved
     *  before anything is asked, and a fresh look. */
    fun opened() {
        val installed = UpdateCheck.installedCode(app)
        val saved = UpdateStore.saved(app, installed)
        state.update {
            it.copy(
                update = it.update.copy(
                    sheet = true,
                    installedVersion = UpdateCheck.installedName(app),
                    installedCode = installed,
                    automatic = UpdateStore.automatic(app),
                    release = saved,
                    cannotInstall = saved != null && !UpdateInstall.allowed(app),
                ),
            )
        }
        watchDownload()
        check()
    }

    /** The sheet dismissed. The download, if there is one, carries on: it is
     *  the system's, and the sheet is only its window. */
    fun closed() {
        watching?.cancel()
        watching = null
        state.update { it.copy(update = it.update.copy(sheet = false)) }
    }

    /** A look now: the sheet's own, and its Try again. */
    fun check() {
        if (state.value.update.checking) return
        state.update { it.copy(update = it.update.copy(checking = true, failed = false)) }
        scope.launch {
            val result = withContext(Dispatchers.IO) { checkForUpdates(app) }
            val installed = UpdateCheck.installedCode(app)
            state.update { current ->
                current.copy(
                    update = current.update.copy(
                        checking = false,
                        answered = true,
                        failed = result.isFailure,
                        installedVersion = UpdateCheck.installedName(app),
                        installedCode = installed,
                        release = UpdateStore.saved(app, installed),
                        cannotInstall = !UpdateInstall.allowed(app),
                    ),
                )
            }
            if (result.isFailure) log.tell(Strings.get(R.string.update_check_failed))
            watchDownload()
        }
    }

    /** The switch under the row: the job is armed or taken away with it. */
    fun setAutomatic(on: Boolean) {
        UpdateStore.setAutomatic(app, on)
        if (on) UpdateCheckWorker.arm(app) else UpdateCheckWorker.disarm(app)
        state.update { it.copy(update = it.update.copy(automatic = on)) }
    }

    /**
     * Install Joseph. One button for the whole of it, as the feature asks: the
     * first tap downloads, and the tap once it is here opens Android's
     * installer - asking for the install permission on the way when Android
     * has not been told yet.
     */
    fun install() {
        val release = state.value.update.release ?: return
        if (state.value.update.download?.finished != true) {
            download(release)
            return
        }
        if (!UpdateInstall.allowed(app)) {
            state.update { it.copy(update = it.update.copy(cannotInstall = true)) }
            UpdateInstall.askToAllow(app)
            return
        }
        UpdateInstall.install(app, release).onFailure {
            log.tell(Strings.get(R.string.update_install_failed))
        }
    }

    private fun download(release: Release) {
        if (release.apkUrl == null) {
            log.tell(Strings.get(R.string.update_no_apk))
            return
        }
        scope.launch {
            val id = withContext(Dispatchers.IO) { UpdateDownload.start(app, release) }
            if (id == null) {
                log.tell(Strings.get(R.string.update_download_failed))
                return@launch
            }
            watchDownload()
        }
    }

    /**
     * The download's progress, while one is going: asked of DownloadManager a
     * few times a second and put in the state, so the sheet's bar moves. The
     * loop ends with the download - done, failed, or its record gone - and
     * with the sheet.
     */
    private fun watchDownload() {
        val release = state.value.update.release ?: return
        watching?.cancel()
        watching = scope.launch {
            while (isActive) {
                val progress = withContext(Dispatchers.IO) { UpdateDownload.state(app, release) }
                state.update { it.copy(update = it.update.copy(download = progress)) }
                if (progress == null || !progress.running) break
                delay(PROGRESS_MS)
            }
        }
    }

    private companion object {
        /** Four looks a second is smoother than the eye needs and cheap: one
         *  binder query each. */
        const val PROGRESS_MS = 400L
    }
}
