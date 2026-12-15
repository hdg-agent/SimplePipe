package com.hdg.simplepipe.feature.subscriptions

import android.icu.text.CompactDecimalFormat
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.hdg.simplepipe.core.data.model.Subscription
import com.hdg.simplepipe.core.designsystem.theme.SimplePipeTheme
import com.hdg.simplepipe.feature.subscriptions.SubscriptionsViewModel.FileKind
import org.koin.compose.viewmodel.koinViewModel
import java.util.Locale

/** Subscribed channels, with NewPipe import and export. */
@Composable
fun SubscriptionsScreen(
    onOpenChannel: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SubscriptionsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            // A backup's settings are only applied if the user asks, as NewPipe does.
            val settings = (message as? SubscriptionsMessage.Imported)?.report?.settings
            val result =
                snackbarHostState.showSnackbar(
                    message = message.text(resources),
                    actionLabel = settings?.let { resources.getString(R.string.subscriptions_apply_settings) },
                    withDismissAction = settings != null,
                    duration = if (settings != null) SnackbarDuration.Long else SnackbarDuration.Short,
                )
            if (settings != null && result == SnackbarResult.ActionPerformed) viewModel.applyNewPipeSettings(settings)
        }
    }

    var pendingExport by rememberSaveable { mutableStateOf<FileKind?>(null) }
    var pendingImport by rememberSaveable { mutableStateOf<FileKind?>(null) }
    val openDocument =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            val kind = pendingImport
            if (uri != null && kind != null) viewModel.import(uri, kind)
            pendingImport = null
        }
    val createZip =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(MIME_ZIP)) { uri: Uri? ->
            if (uri != null) viewModel.export(uri, FileKind.BACKUP)
            pendingExport = null
        }
    val createJson =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(MIME_JSON)) { uri: Uri? ->
            if (uri != null) viewModel.export(uri, FileKind.SUBSCRIPTIONS)
            pendingExport = null
        }

    Box(modifier = modifier.fillMaxSize()) {
        SubscriptionsContent(
            state = state,
            onImport = { kind ->
                pendingImport = kind
                // Some file managers report zip and JSON files with a generic type.
                openDocument.launch(
                    when (kind) {
                        FileKind.BACKUP -> arrayOf(MIME_ZIP, MIME_ZIP_COMPRESSED, MIME_BINARY)
                        FileKind.SUBSCRIPTIONS -> arrayOf(MIME_JSON, MIME_TEXT, MIME_BINARY)
                    },
                )
            },
            onExport = { kind ->
                pendingExport = kind
                when (kind) {
                    FileKind.BACKUP -> createZip.launch("SimplePipe-NewPipe-backup.zip")
                    FileKind.SUBSCRIPTIONS -> createJson.launch("SimplePipe-subscriptions.json")
                }
            },
            onUnsubscribe = viewModel::unsubscribe,
            onOpenChannel = onOpenChannel,
        )
        SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
internal fun SubscriptionsContent(
    state: SubscriptionsUiState,
    onImport: (FileKind) -> Unit,
    onExport: (FileKind) -> Unit,
    onUnsubscribe: (Long) -> Unit,
    onOpenChannel: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var unsubscribing by remember { mutableStateOf<Subscription?>(null) }
    Column(modifier = modifier.fillMaxSize()) {
        BackupActions(enabled = !state.isBusy, onImport = onImport, onExport = onExport)
        if (state.isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        when {
            state.isLoading -> {
                Unit
            }

            state.subscriptions.isEmpty() -> {
                Text(
                    text = stringResource(R.string.subscriptions_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                )
            }

            else -> {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    item {
                        Text(
                            text =
                                pluralStringResource(
                                    R.plurals.subscriptions_count,
                                    state.subscriptions.size,
                                    state.subscriptions.size,
                                ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    items(state.subscriptions, key = { it.id }) { subscription ->
                        SubscriptionRow(
                            subscription = subscription,
                            onClick = { onOpenChannel(subscription.url) },
                            onUnsubscribe = { unsubscribing = subscription },
                        )
                    }
                }
            }
        }
    }
    unsubscribing?.let { subscription ->
        AlertDialog(
            onDismissRequest = { unsubscribing = null },
            title = { Text(stringResource(R.string.subscriptions_unsubscribe_title, subscription.name)) },
            text = { Text(stringResource(R.string.subscriptions_unsubscribe_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUnsubscribe(subscription.id)
                        unsubscribing = null
                    },
                ) { Text(stringResource(R.string.subscriptions_unsubscribe)) }
            },
            dismissButton = {
                TextButton(onClick = { unsubscribing = null }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun BackupActions(
    enabled: Boolean,
    onImport: (FileKind) -> Unit,
    onExport: (FileKind) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FileMenuButton(
            label = stringResource(R.string.subscriptions_import),
            enabled = enabled,
            onSelect = onImport,
            modifier = Modifier.weight(1f),
        )
        FileMenuButton(
            label = stringResource(R.string.subscriptions_export),
            enabled = enabled,
            onSelect = onExport,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun FileMenuButton(
    label: String,
    enabled: Boolean,
    onSelect: (FileKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedButton(onClick = { expanded = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(label)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.subscriptions_file_backup)) },
                onClick = {
                    expanded = false
                    onSelect(FileKind.BACKUP)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.subscriptions_file_json)) },
                onClick = {
                    expanded = false
                    onSelect(FileKind.SUBSCRIPTIONS)
                },
            )
        }
    }
}

@Composable
private fun SubscriptionRow(
    subscription: Subscription,
    onClick: () -> Unit,
    onUnsubscribe: () -> Unit,
) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = {
            AsyncImage(
                model = subscription.avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        },
        headlineContent = { Text(subscription.name, maxLines = 1) },
        supportingContent =
            when {
                subscription.refreshError != null -> {
                    {
                        Text(
                            text = stringResource(R.string.subscriptions_refresh_failed),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                subscription.subscriberCount != null -> {
                    {
                        val count = subscription.subscriberCount ?: 0
                        val quantity = count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                        Text(pluralStringResource(R.plurals.subscriptions_subscribers, quantity, compactCount(count)))
                    }
                }

                else -> {
                    null
                }
            },
        trailingContent = {
            IconButton(onClick = onUnsubscribe) {
                Icon(
                    painter = painterResource(R.drawable.ic_remove_circle),
                    contentDescription = stringResource(R.string.subscriptions_unsubscribe),
                )
            }
        },
    )
}

private fun SubscriptionsMessage.text(resources: android.content.res.Resources): String =
    when (this) {
        is SubscriptionsMessage.Imported -> {
            resources.getString(
                R.string.subscriptions_imported,
                report.subscriptions.imported,
                report.subscriptions.alreadyPresent,
                report.subscriptions.skippedOtherServices,
            )
        }

        SubscriptionsMessage.Exported -> {
            resources.getString(R.string.subscriptions_exported)
        }

        SubscriptionsMessage.SettingsApplied -> {
            resources.getString(R.string.subscriptions_settings_applied)
        }

        is SubscriptionsMessage.Failed -> {
            resources.getString(
                when (reason) {
                    SubscriptionsMessage.Reason.NOT_A_NEWPIPE_FILE -> R.string.subscriptions_error_not_newpipe
                    SubscriptionsMessage.Reason.NEWER_NEWPIPE_VERSION -> R.string.subscriptions_error_newer_version
                    SubscriptionsMessage.Reason.FILE_ACCESS -> R.string.subscriptions_error_file
                },
            )
        }
    }

private fun compactCount(count: Long): String =
    CompactDecimalFormat.getInstance(Locale.getDefault(), CompactDecimalFormat.CompactStyle.SHORT).format(count)

private const val MIME_ZIP = "application/zip"
private const val MIME_ZIP_COMPRESSED = "application/x-zip-compressed"
private const val MIME_JSON = "application/json"
private const val MIME_TEXT = "text/plain"
private const val MIME_BINARY = "application/octet-stream"

@Preview(showBackground = true)
@Composable
private fun SubscriptionsContentPreview() {
    SimplePipeTheme(dynamicColor = false) {
        SubscriptionsContent(
            state =
                SubscriptionsUiState(
                    subscriptions =
                        listOf(
                            Subscription(
                                1,
                                "https://www.youtube.com/channel/UC1",
                                "Channel one",
                                null,
                                12_000,
                                0,
                                null,
                            ),
                            Subscription(
                                2,
                                "https://www.youtube.com/channel/UC2",
                                "Channel two",
                                null,
                                null,
                                null,
                                "Network",
                            ),
                        ),
                    isLoading = false,
                ),
            onImport = {},
            onExport = {},
            onUnsubscribe = {},
            onOpenChannel = {},
        )
    }
}
