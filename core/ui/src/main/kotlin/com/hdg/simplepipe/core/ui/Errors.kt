package com.hdg.simplepipe.core.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hdg.simplepipe.core.extractor.model.ExtractionException

/** Why a YouTube request failed, in words the user can act on. */
@StringRes
fun ExtractionException.messageRes(): Int =
    when (this) {
        is ExtractionException.Network -> R.string.ui_error_network
        is ExtractionException.BlockedByYouTube -> R.string.ui_error_blocked
        is ExtractionException.Unavailable -> R.string.ui_error_unavailable
        is ExtractionException.AgeRestricted -> R.string.ui_error_age_restricted
        is ExtractionException.NotInCountry -> R.string.ui_error_not_in_country
        is ExtractionException.PaidOrMembersOnly -> R.string.ui_error_paid
        is ExtractionException.UnsupportedUrl -> R.string.ui_error_unsupported_url
        is ExtractionException.Parsing -> R.string.ui_error_parsing
    }

/** A centered message, with a retry button when [onRetry] is given. */
@Composable
fun MessageBlock(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (onRetry != null) {
            TextButton(onClick = onRetry) { Text(stringResource(R.string.ui_retry)) }
        }
    }
}
