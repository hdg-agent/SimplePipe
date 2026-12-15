package com.hdg.simplepipe.feature.subscriptions

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hdg.simplepipe.core.backup.BackupException
import com.hdg.simplepipe.core.backup.ImportReport
import com.hdg.simplepipe.core.backup.NewPipeBackupManager
import com.hdg.simplepipe.core.backup.NewPipeSettings
import com.hdg.simplepipe.core.data.SubscriptionRepository
import com.hdg.simplepipe.core.data.model.AppVersion
import com.hdg.simplepipe.core.data.model.Subscription
import com.hdg.simplepipe.core.data.settings.SettingsRepository
import com.hdg.simplepipe.core.data.work.FeedRefreshScheduler
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException

data class SubscriptionsUiState(
    val subscriptions: List<Subscription> = emptyList(),
    val isLoading: Boolean = true,
    /** An import or export is running. */
    val isBusy: Boolean = false,
)

sealed interface SubscriptionsMessage {
    data class Imported(
        val report: ImportReport,
    ) : SubscriptionsMessage

    data object Exported : SubscriptionsMessage

    /** The settings of a NewPipe backup were applied. */
    data object SettingsApplied : SubscriptionsMessage

    data class Failed(
        val reason: Reason,
    ) : SubscriptionsMessage

    enum class Reason {
        NOT_A_NEWPIPE_FILE,
        NEWER_NEWPIPE_VERSION,
        FILE_ACCESS,
    }
}

class SubscriptionsViewModel(
    private val subscriptionRepository: SubscriptionRepository,
    private val backupManager: NewPipeBackupManager,
    private val refreshScheduler: FeedRefreshScheduler,
    private val settingsRepository: SettingsRepository,
    private val contentResolver: ContentResolver,
    private val appVersion: AppVersion,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val busy = MutableStateFlow(false)
    private val messageChannel = Channel<SubscriptionsMessage>(Channel.BUFFERED)

    val messages: Flow<SubscriptionsMessage> = messageChannel.receiveAsFlow()

    val uiState: StateFlow<SubscriptionsUiState> =
        combine(subscriptionRepository.observeSubscriptions(), busy) { subscriptions, busy ->
            SubscriptionsUiState(subscriptions = subscriptions, isLoading = false, isBusy = busy)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SubscriptionsUiState())

    /** Imports a NewPipe backup zip, or a subscriptions JSON file, from [uri]. */
    fun import(
        uri: Uri,
        kind: FileKind,
    ) = runFileOperation {
        val report =
            contentResolver.openInputStream(uri)?.use { input ->
                when (kind) {
                    FileKind.BACKUP -> backupManager.importBackup(input)
                    FileKind.SUBSCRIPTIONS -> backupManager.importSubscriptions(input)
                }
            } ?: throw FileNotFoundException(uri.toString())
        if (report.subscriptions.imported > 0) refreshScheduler.refreshNow()
        SubscriptionsMessage.Imported(report)
    }

    /** Exports to [uri] in NewPipe's format, so that NewPipe (or SimplePipe) can import it. */
    fun export(
        uri: Uri,
        kind: FileKind,
    ) = runFileOperation {
        contentResolver.openOutputStream(uri)?.use { output ->
            when (kind) {
                FileKind.BACKUP -> backupManager.exportBackup(output)
                FileKind.SUBSCRIPTIONS -> backupManager.exportSubscriptions(output, appVersion.name, appVersion.code)
            }
        } ?: throw FileNotFoundException(uri.toString())
        SubscriptionsMessage.Exported
    }

    /** Applies the settings found in a NewPipe backup, once the user agreed. */
    fun applyNewPipeSettings(settings: NewPipeSettings) {
        viewModelScope.launch {
            settingsRepository.apply(settings)
            messageChannel.send(SubscriptionsMessage.SettingsApplied)
        }
    }

    fun unsubscribe(id: Long) {
        viewModelScope.launch { subscriptionRepository.unsubscribe(id) }
    }

    private fun runFileOperation(operation: suspend () -> SubscriptionsMessage) {
        if (busy.value) return
        busy.value = true
        viewModelScope.launch {
            val message =
                try {
                    // Content providers may block when opening a document.
                    withContext(ioDispatcher) { operation() }
                } catch (exception: BackupException.UnsupportedNewPipeVersion) {
                    SubscriptionsMessage.Failed(SubscriptionsMessage.Reason.NEWER_NEWPIPE_VERSION)
                } catch (exception: BackupException) {
                    SubscriptionsMessage.Failed(SubscriptionsMessage.Reason.NOT_A_NEWPIPE_FILE)
                } catch (exception: IOException) {
                    SubscriptionsMessage.Failed(SubscriptionsMessage.Reason.FILE_ACCESS)
                } catch (exception: SecurityException) {
                    SubscriptionsMessage.Failed(SubscriptionsMessage.Reason.FILE_ACCESS)
                } finally {
                    busy.value = false
                }
            messageChannel.send(message)
        }
    }

    enum class FileKind {
        /** NewPipe's backup zip (Settings > Backup and restore). */
        BACKUP,

        /** NewPipe's subscriptions JSON export. */
        SUBSCRIPTIONS,
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
