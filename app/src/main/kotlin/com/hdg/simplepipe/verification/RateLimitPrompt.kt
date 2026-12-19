package com.hdg.simplepipe.verification

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import com.hdg.simplepipe.R
import com.hdg.simplepipe.core.extractor.network.YouTubeSession
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import org.koin.compose.koinInject

/**
 * Tells the user, once per block and whatever the screen, that YouTube rate limits the app,
 * and offers to open [YouTubeVerificationScreen] through [onVerify].
 */
@Composable
fun RateLimitPrompt(
    snackbar: SnackbarHostState,
    onVerify: () -> Unit,
    session: YouTubeSession = koinInject(),
) {
    val currentOnVerify by rememberUpdatedState(onVerify)
    val message = stringResource(R.string.verification_prompt)
    val action = stringResource(R.string.verification_prompt_action)
    LaunchedEffect(session, message, action) {
        session.block
            .map { it != null }
            .distinctUntilChanged()
            .filter { it }
            .collect {
                val result =
                    snackbar.showSnackbar(
                        message = message,
                        actionLabel = action,
                        withDismissAction = true,
                        duration = SnackbarDuration.Long,
                    )
                if (result == SnackbarResult.ActionPerformed) currentOnVerify()
            }
    }
}
