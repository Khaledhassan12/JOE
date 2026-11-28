package com.khaledhassan.joseph.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import com.khaledhassan.joseph.language.Language
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.update.Release
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Settings' Check Updates, as a sheet from the bottom: the app's own icon, the
 * version that is running and the one that is waiting, what the release says,
 * how big it is and when it was published - and, at the foot, the one button
 * that downloads it and then installs it.
 *
 * ONE BUTTON FOR THE WHOLE THING, as asked: Install Joseph starts the download,
 * the same button with the same words finishes it, and its label says what it
 * is doing in between rather than turning into a second control. The bar under
 * it is the download's own progress, read from DownloadManager, so a download
 * that was interrupted and carried on shows where it really is.
 *
 * IT NEVER LIES ABOUT STATE. Three different silences look alike from outside
 * - not asked yet, asked and nothing newer, asked and no answer - and the sheet
 * words each of them differently, because "You have the newest version" on a
 * phone with no network is the one thing this must not say.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UpdateSheet(state: UiState, vm: MainViewModel) {
    val update = state.update
    val release = update.release
    val haptics = LocalHapticFeedback.current

    ModalBottomSheet(
        onDismissRequest = vm::closeUpdateSheet,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        ) {
            // The version running: the one Settings' About row shows, read
            // off the package manager (Reading), and the controller's own
            // reading of it when that has not landed yet.
            Header(update, release, state.appVersion.ifBlank { update.installedVersion })

            when {
                release != null -> ReleaseBody(release)
                update.checking -> Waiting()
                update.failed -> Text(
                    stringResource(R.string.update_check_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 20.dp),
                )
                else -> Text(
                    stringResource(R.string.settings_up_to_date),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 20.dp),
                )
            }

            val progress = update.download
            if (progress != null && progress.running) {
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                )
            }

            if (release != null && update.cannotInstall) {
                Text(
                    stringResource(R.string.update_allow_installs),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 20.dp),
                )
            }

            Button(
                onClick = {
                    haptics.tap()
                    if (release == null) vm.checkForUpdates() else vm.installUpdate()
                },
                enabled = release != null || !update.checking,
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp).height(52.dp),
            ) {
                Text(buttonWords(update, release))
            }

            if (release != null && !release.hasApk) {
                TextButton(
                    onClick = { vm.openUrl(release.pageUrl) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) {
                    Icon(SettingsIcons.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        stringResource(R.string.update_open_on_github),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

/** The icon, Joseph with the new version, and the two versions side by side:
 *  what is on the phone, and what it would become. */
@Composable
private fun Header(update: UpdateUi, release: Release?, installed: String) {
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The app's own icon, read off the package manager like any app's is
        // (rememberAppIcon): the same picture the notification shows.
        val icon = rememberAppIcon(listOf(context.packageName), 56.dp)
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp))) {
            if (icon != null) {
                Image(bitmap = icon, contentDescription = null, modifier = Modifier.fillMaxSize())
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                if (release != null) {
                    stringResource(R.string.update_title, release.versionName)
                } else {
                    stringResource(R.string.settings_check_updates)
                },
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                if (release != null) {
                    // The difference between the two, in the words of the
                    // language: "1.8.1 → 1.9.0" reads backwards in Arabic.
                    stringResource(R.string.update_versions, installed, release.versionName)
                } else {
                    stringResource(R.string.update_you_have, installed)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** What the release says, and the two facts about the file: its size and when
 *  it was published. The notes scroll in a box of their own - a release can be
 *  a page long, and the button must stay reachable under it. */
@Composable
private fun ReleaseBody(release: Release) {
    Column(Modifier.fillMaxWidth().padding(top = 20.dp)) {
        Text(stringResource(R.string.update_whats_new), style = MaterialTheme.typography.titleSmall)
        Text(
            if (release.notes.isBlank()) AnnotatedString(stringResource(R.string.update_no_notes)) else ReleaseNotesText.render(ReleaseNotesText.forLanguage(release.notes, Language.isArabic(LocalContext.current))),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 8.dp)
                .heightIn(max = 220.dp)
                .verticalScroll(rememberScrollState()),
        )
        val facts = listOfNotNull(
            release.apkSize.takeIf { it > 0 }?.let { stringResource(R.string.update_size, megabytes(it)) },
            release.publishedAt.takeIf { it > 0 }?.let { stringResource(R.string.update_published, publishedOn(it)) },
        )
        if (facts.isNotEmpty()) {
            Text(
                facts.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

/** A look in flight: the row under the header says so with a spinner beside
 *  it, as the app says anything that is being worked out. */
@Composable
private fun Waiting() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(
            stringResource(R.string.settings_checking_for_updates),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The one button's words, which say what the next tap does. */
@Composable
private fun buttonWords(update: UpdateUi, release: Release?): String {
    val progress = update.download
    return when {
        release == null && update.checking -> stringResource(R.string.update_checking)
        release == null && update.failed -> stringResource(R.string.update_try_again)
        release == null -> stringResource(R.string.settings_up_to_date)
        progress != null && progress.running ->
            stringResource(R.string.update_downloading, percent(progress.fraction))
        else -> stringResource(R.string.update_install)
    }
}

/** 42 for 0.42, in Latin digits in every language (Locale.US), as every number
 *  the app prints. */
private fun percent(fraction: Float): String = "%d".format(Locale.US, (fraction * 100).toInt().coerceIn(0, 100))

/** "22" for 22.5 MB: about is enough, and a decimal point is not. */
private fun megabytes(bytes: Long): String = "%d".format(Locale.US, bytes / (1024 * 1024))

/** The date a release was published, in the phone's own words for a date, in
 *  Latin digits as the looks' fonts need. */
private fun publishedOn(millis: Long): String =
    SimpleDateFormat("d MMM yyyy", Locale.US).format(Date(millis))
