package com.rendyhd.vicu.ui.screens.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rendyhd.vicu.data.local.LatestRelease
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.about_all_changes
import com.rendyhd.vicu.resources.about_all_release_notes
import com.rendyhd.vicu.resources.about_app_icon
import com.rendyhd.vicu.resources.about_auto_check
import com.rendyhd.vicu.resources.about_auto_check_description
import com.rendyhd.vicu.resources.about_check_failed
import com.rendyhd.vicu.resources.about_check_now
import com.rendyhd.vicu.resources.about_checked_at
import com.rendyhd.vicu.resources.about_checking
import com.rendyhd.vicu.resources.about_copy_details
import com.rendyhd.vicu.resources.about_copy_details_description
import com.rendyhd.vicu.resources.about_details_copied
import com.rendyhd.vicu.resources.about_download_note
import com.rendyhd.vicu.resources.about_download_update
import com.rendyhd.vicu.resources.about_help
import com.rendyhd.vicu.resources.about_not_checked
import com.rendyhd.vicu.resources.about_privacy_policy
import com.rendyhd.vicu.resources.about_read_full_notes
import com.rendyhd.vicu.resources.about_released
import com.rendyhd.vicu.resources.about_report_problem
import com.rendyhd.vicu.resources.about_server
import com.rendyhd.vicu.resources.about_server_version
import com.rendyhd.vicu.resources.about_skip_version
import com.rendyhd.vicu.resources.about_skipped
import com.rendyhd.vicu.resources.about_source_app_store
import com.rendyhd.vicu.resources.about_source_code
import com.rendyhd.vicu.resources.about_source_github
import com.rendyhd.vicu.resources.about_source_play
import com.rendyhd.vicu.resources.about_source_test
import com.rendyhd.vicu.resources.about_source_testflight
import com.rendyhd.vicu.resources.about_store_app_store_button
import com.rendyhd.vicu.resources.about_store_app_store_text
import com.rendyhd.vicu.resources.about_store_app_store_title
import com.rendyhd.vicu.resources.about_store_play_button
import com.rendyhd.vicu.resources.about_store_play_text
import com.rendyhd.vicu.resources.about_store_play_title
import com.rendyhd.vicu.resources.about_store_testflight_button
import com.rendyhd.vicu.resources.about_store_testflight_text
import com.rendyhd.vicu.resources.about_store_testflight_title
import com.rendyhd.vicu.resources.about_test_build_text
import com.rendyhd.vicu.resources.about_test_build_title
import com.rendyhd.vicu.resources.about_up_to_date
import com.rendyhd.vicu.resources.about_update_available
import com.rendyhd.vicu.resources.about_update_you_have
import com.rendyhd.vicu.resources.about_update_you_have_released
import com.rendyhd.vicu.resources.about_updates
import com.rendyhd.vicu.resources.about_version
import com.rendyhd.vicu.resources.about_version_no_build
import com.rendyhd.vicu.resources.about_whats_new_in
import com.rendyhd.vicu.resources.common_close
import com.rendyhd.vicu.ui.components.shared.LocalDateFormat
import com.rendyhd.vicu.ui.components.shared.copyPlainText
import com.rendyhd.vicu.ui.components.shared.LocalClockDay
import com.rendyhd.vicu.util.AppMessages
import com.rendyhd.vicu.util.DateContext
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.InstallSource
import com.rendyhd.vicu.util.ReleaseNotes
import kotlinx.coroutines.launch
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Instant

private const val RELEASES_URL = "https://github.com/rendyhd/Vicu-Mobile/releases" // i18n-ignore: an address
private const val ISSUES_URL = "https://github.com/rendyhd/Vicu-Mobile/issues/new/choose" // i18n-ignore: an address
private const val SOURCE_URL = "https://github.com/rendyhd/Vicu-Mobile" // i18n-ignore: an address
private const val PRIVACY_URL = "https://github.com/rendyhd/Vicu-Mobile/blob/main/docs/privacy-policy.md" // i18n-ignore: an address
private const val PLAY_URL = "https://play.google.com/store/apps/details?id=com.rendyhd.vicu" // i18n-ignore: an address
private const val APP_STORE_URL = "https://apps.apple.com/app/id6824149978" // i18n-ignore: an address
private const val TESTFLIGHT_URL = "https://testflight.apple.com/join/c6wuvXrH" // i18n-ignore: an address

/** How many item titles a short "What's new" list shows before "All 8 changes in 3.0.2". */
private const val HIGHLIGHTS_SHOWN = 5

/** Which release notes are open full screen: the installed version's or the newer one's. */
private enum class OpenNotes { INSTALLED, NEWER }

/**
 * Settings, About (issue 123): the version and where it came from, Updates (a check of GitHub for
 * an install from GitHub, a link to the store otherwise), the installed version's release notes
 * and Help and details. Mockups: the "About page in Settings (issue 123)" canvas.
 */
@Composable
internal fun AboutTab(
    listState: LazyListState,
    viewModel: AboutViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboard.current
    val messages: AppMessages = koinInject()
    val scope = rememberCoroutineScope()
    // Kept by name: iOS restores only the saveable types its codec knows (UiStateCodec).
    var openNotesName by rememberSaveable { mutableStateOf<String?>(null) }
    val openNotes = openNotesName?.let { name -> OpenNotes.entries.firstOrNull { it.name == name } }
    fun showNotes(which: OpenNotes?) {
        openNotesName = which?.name
    }
    val copiedLabel = stringResource(Res.string.about_copy_details)

    LazyColumn(modifier = Modifier.fillMaxSize(), state = listState) {
        item(key = "app") { AppBlock(state) }

        item(key = "updates_header") {
            SectionHeader(icon = Icons.Outlined.SystemUpdate, title = stringResource(Res.string.about_updates))
        }
        item(key = "updates") {
            UpdatesCard(
                state = state,
                onCheckNow = viewModel::checkNow,
                onOpen = { uriHandler.openUri(it) },
                onSkip = viewModel::skip,
                onReadNotes = { showNotes(OpenNotes.NEWER) },
            )
        }
        if (state.source.checksGitHub) {
            item(key = "auto_check") {
                SwitchRow(
                    label = stringResource(Res.string.about_auto_check),
                    description = stringResource(Res.string.about_auto_check_description),
                    checked = state.updates.autoCheck,
                    onCheckedChange = viewModel::setAutoCheck,
                )
            }
        }

        if (!state.installedNotes.isEmpty) {
            item(key = "notes_header") {
                SectionHeader(
                    icon = Icons.Outlined.AutoAwesome,
                    title = stringResource(Res.string.about_whats_new_in, state.installedNotesVersion),
                )
            }
            item(key = "notes") {
                AboutCard {
                    releasedText(state.installedReleasedAt)?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Highlights(state.installedNotes.highlights.take(HIGHLIGHTS_SHOWN))
                    val count = state.installedNotes.items.size
                    TextButton(onClick = { showNotes(OpenNotes.INSTALLED) }) {
                        Text(pluralStringResource(Res.plurals.about_all_changes, count, count, state.installedNotesVersion))
                    }
                }
            }
        }

        item(key = "help_header") {
            SectionHeader(icon = Icons.AutoMirrored.Outlined.HelpOutline, title = stringResource(Res.string.about_help))
        }
        if (state.serverUrl.isNotEmpty()) {
            item(key = "server") {
                LinkRow(
                    icon = Icons.Outlined.Dns,
                    title = stringResource(Res.string.about_server),
                    description = if (state.serverVersion.isEmpty()) {
                        state.serverUrl
                    } else {
                        state.serverUrl + " · " + stringResource(Res.string.about_server_version, state.serverVersion) // i18n-ignore: a separator
                    },
                    trailingIcon = null,
                    onClick = null,
                )
            }
        }
        item(key = "copy") {
            LinkRow(
                icon = Icons.Outlined.ContentCopy,
                title = copiedLabel,
                description = stringResource(Res.string.about_copy_details_description),
                trailingIcon = null,
                onClick = {
                    scope.launch {
                        clipboard.copyPlainText(copiedLabel, viewModel.bugReportDetails())
                        messages.post(UiText.Res(Res.string.about_details_copied))
                    }
                },
            )
        }
        item(key = "report") {
            LinkRow(
                icon = Icons.Outlined.BugReport,
                title = stringResource(Res.string.about_report_problem),
                onClick = { uriHandler.openUri(ISSUES_URL) },
            )
        }
        item(key = "source") {
            LinkRow(
                icon = Icons.Outlined.Code,
                title = stringResource(Res.string.about_source_code),
                onClick = { uriHandler.openUri(SOURCE_URL) },
            )
        }
        item(key = "privacy") {
            LinkRow(
                icon = Icons.Outlined.Policy,
                title = stringResource(Res.string.about_privacy_policy),
                onClick = { uriHandler.openUri(PRIVACY_URL) },
            )
        }
        item(key = "bottom") { Spacer(Modifier.height(24.dp)) }
    }

    when (openNotes) {
        OpenNotes.INSTALLED -> ReleaseNotesDialog(
            notes = state.installedNotes,
            version = state.installedNotesVersion,
            onOpenReleases = { uriHandler.openUri(RELEASES_URL) },
            onDismiss = { showNotes(null) },
        )
        OpenNotes.NEWER -> {
            val notes = state.newerNotes
            val available = state.updates.available
            // Nothing to show once the newer version is gone (installed meanwhile): the dialog stays closed.
            if (notes != null && available != null) {
                ReleaseNotesDialog(
                    notes = notes,
                    version = available.version,
                    onOpenReleases = { uriHandler.openUri(available.pageUrl) },
                    onDismiss = { showNotes(null) },
                )
            }
        }
        null -> Unit
    }
}

@Composable
private fun AppBlock(state: AboutUiState) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(Res.drawable.about_app_icon),
            contentDescription = null,
            modifier = Modifier.size(56.dp).clip(CircleShape),
        )
        Spacer(Modifier.width(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "Vicu", // i18n-ignore: the app's name
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                if (state.buildNumber.isEmpty()) {
                    stringResource(Res.string.about_version_no_build, state.versionName)
                } else {
                    stringResource(Res.string.about_version, state.versionName, state.buildNumber)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    stringResource(sourceLabel(state.source)),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

private fun sourceLabel(source: InstallSource) = when (source) {
    InstallSource.GITHUB -> Res.string.about_source_github
    InstallSource.GOOGLE_PLAY -> Res.string.about_source_play
    InstallSource.APP_STORE -> Res.string.about_source_app_store
    InstallSource.TESTFLIGHT -> Res.string.about_source_testflight
    InstallSource.TEST_BUILD -> Res.string.about_source_test
}

@Composable
private fun UpdatesCard(
    state: AboutUiState,
    onCheckNow: () -> Unit,
    onOpen: (String) -> Unit,
    onSkip: (String) -> Unit,
    onReadNotes: () -> Unit,
) {
    val updates = state.updates
    when (state.source) {
        InstallSource.GITHUB -> {
            val available = updates.available
            if (available != null) {
                UpdateAvailableCard(state, available, onOpen, onSkip, onReadNotes)
            } else {
                AboutCard {
                    Text(
                        stringResource(
                            when {
                                updates.checking -> Res.string.about_checking
                                updates.failed -> Res.string.about_check_failed
                                updates.lastCheckedAt == null -> Res.string.about_not_checked
                                else -> Res.string.about_up_to_date
                            },
                        ),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    updates.lastCheckedAt?.let { at ->
                        Text(
                            stringResource(Res.string.about_checked_at, checkedText(at)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalButton(onClick = onCheckNow, enabled = !updates.checking) {
                        Text(stringResource(Res.string.about_check_now))
                    }
                }
            }
        }
        InstallSource.GOOGLE_PLAY -> StoreCard(
            Res.string.about_store_play_title, Res.string.about_store_play_text, Res.string.about_store_play_button,
        ) { onOpen(PLAY_URL) }
        InstallSource.APP_STORE -> StoreCard(
            Res.string.about_store_app_store_title, Res.string.about_store_app_store_text, Res.string.about_store_app_store_button,
        ) { onOpen(APP_STORE_URL) }
        InstallSource.TESTFLIGHT -> StoreCard(
            Res.string.about_store_testflight_title, Res.string.about_store_testflight_text, Res.string.about_store_testflight_button,
        ) { onOpen(TESTFLIGHT_URL) }
        InstallSource.TEST_BUILD -> AboutCard {
            Text(stringResource(Res.string.about_test_build_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(Res.string.about_test_build_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun UpdateAvailableCard(
    state: AboutUiState,
    available: LatestRelease,
    onOpen: (String) -> Unit,
    onSkip: (String) -> Unit,
    onReadNotes: () -> Unit,
) {
    AboutCard(highlighted = true) {
        Text(
            stringResource(Res.string.about_update_available, available.version),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        val released = releasedDate(available.publishedAt)
        Text(
            if (released == null) {
                stringResource(Res.string.about_update_you_have, state.versionName)
            } else {
                stringResource(Res.string.about_update_you_have_released, state.versionName, released)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        val notes = state.newerNotes
        if (notes != null && notes.highlights.isNotEmpty()) {
            Text(
                stringResource(Res.string.about_whats_new_in, available.version),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 4.dp),
            )
            Highlights(notes.highlights.take(HIGHLIGHTS_SHOWN))
            TextButton(onClick = onReadNotes) { Text(stringResource(Res.string.about_read_full_notes)) }
        }
        Button(onClick = { onOpen(available.downloadUrl) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.about_download_update))
        }
        if (state.updates.isSkipped) {
            Text(
                stringResource(Res.string.about_skipped),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        } else {
            TextButton(onClick = { onSkip(available.version) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.about_skip_version))
            }
        }
        Text(
            stringResource(Res.string.about_download_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
private fun StoreCard(
    title: org.jetbrains.compose.resources.StringResource,
    text: org.jetbrains.compose.resources.StringResource,
    button: org.jetbrains.compose.resources.StringResource,
    onOpen: () -> Unit,
) {
    AboutCard {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FilledTonalButton(onClick = onOpen) {
            Text(stringResource(button))
            Spacer(Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun AboutCard(highlighted: Boolean = false, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = if (highlighted) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { content() }
    }
}

@Composable
private fun Highlights(lines: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEach { line ->
            Row {
                Text("•", style = MaterialTheme.typography.bodyLarge) // i18n-ignore: a bullet
                Spacer(Modifier.width(10.dp))
                // Notes without bold titles give whole paragraphs; the full notes are one tap away.
                Text(line, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun LinkRow(
    icon: ImageVector,
    title: String,
    description: String? = null,
    trailingIcon: ImageVector? = Icons.AutoMirrored.Outlined.OpenInNew,
    onClick: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (!description.isNullOrEmpty()) {
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (trailingIcon != null) {
            Spacer(Modifier.width(12.dp))
            Icon(trailingIcon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** "today 9:41" for the last check, through [DateDisplay] like every other date in the app. */
@Composable
private fun checkedText(at: Instant): String {
    val day = LocalClockDay.current
    val local = at.toLocalDateTime(day.zone)
    val fmt = LocalDateFormat.current
    return DateDisplay.midSentence(DateDisplay.format(DateContext.ROW, local, day.date, dateOnly = false, fmt = fmt), fmt.words)
}

/** "Tuesday, December 9" from GitHub's ISO time, or null when it is missing or unreadable. */
@Composable
private fun releasedDate(iso: String): String? {
    if (iso.isBlank()) return null
    val instant = runCatching { Instant.parse(iso) }.getOrNull() ?: return null
    val day = LocalClockDay.current
    val local = instant.toLocalDateTime(day.zone)
    return DateDisplay.format(DateContext.HEADER_FULL, local, day.date, dateOnly = true, fmt = LocalDateFormat.current)
}

@Composable
private fun releasedText(iso: String): String? = releasedDate(iso)?.let { stringResource(Res.string.about_released, it) }

/** A version's release notes, full screen: the opening, each section with its items. */
@Composable
private fun ReleaseNotesDialog(
    notes: ReleaseNotes,
    version: String,
    onOpenReleases: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.common_close))
                    }
                    Text(
                        stringResource(Res.string.about_whats_new_in, version),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    state = rememberLazyListState(),
                ) {
                    if (notes.intro.isNotEmpty()) {
                        item(key = "intro") {
                            Text(
                                notes.intro,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            )
                        }
                    }
                    notes.sections.forEachIndexed { index, section ->
                        item(key = "section_$index") {
                            Text(
                                section.heading,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp)
                                    .semantics { heading() },
                            )
                        }
                        if (section.text.isNotEmpty()) {
                            item(key = "section_${index}_text") {
                                Text(
                                    section.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                                )
                            }
                        }
                        section.items.forEachIndexed { i, entry ->
                            item(key = "section_${index}_$i") {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    if (entry.title.isNotEmpty()) {
                                        Text(entry.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                    }
                                    if (entry.body.isNotEmpty()) {
                                        Text(
                                            entry.body,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item(key = "releases") {
                        Box(Modifier.padding(horizontal = 8.dp, vertical = 16.dp)) {
                            TextButton(onClick = onOpenReleases) {
                                Text(stringResource(Res.string.about_all_release_notes))
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
