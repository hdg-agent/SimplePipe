package com.hdg.simplepipe.crash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.hdg.simplepipe.R
import com.hdg.simplepipe.core.ui.ExternalLinks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

/**
 * After a crash, offers once to share its report (by mail, a messaging app, a note…). The
 * report is forgotten whatever the user chooses.
 */
@Composable
internal fun CrashReportDialog(reporter: CrashReporter = koinInject()) {
    var report by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(reporter) {
        report = withContext(Dispatchers.IO) { reporter.lastReport() }
    }
    val shown = report ?: return
    val context = LocalContext.current
    val shareSubject = stringResource(R.string.crash_share_subject)
    val dismiss = {
        report = null
        scope.launch(Dispatchers.IO) { reporter.clear() }
        Unit
    }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(stringResource(R.string.crash_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.crash_message))
                SelectionContainer {
                    Text(
                        text = shown,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.heightIn(max = REPORT_MAX_HEIGHT.dp).verticalScroll(rememberScrollState()),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    ExternalLinks.share(context, shown, shareSubject)
                    dismiss()
                },
            ) { Text(stringResource(R.string.crash_share)) }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.crash_dismiss)) } },
    )
}

private const val REPORT_MAX_HEIGHT = 240
