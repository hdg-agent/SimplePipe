package com.hdg.simplepipe.verification

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.hdg.simplepipe.R
import com.hdg.simplepipe.core.extractor.network.VerificationCookies
import com.hdg.simplepipe.core.extractor.network.YouTubeSession
import org.koin.compose.koinInject

/**
 * Lets the user prove to YouTube that they are not a bot, as in a browser: YouTube's page opens
 * in a web view with SimplePipe's user agent, shows its captcha when it blocks the IP, and the
 * cookies it then sets are given to [session] for every later request (ADR 0017).
 *
 * The cookies are collected on every page and when the screen is left, by [onDone] or by the
 * back gesture: leaving is how the user says the check is over.
 */
@Composable
fun YouTubeVerificationScreen(
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    session: YouTubeSession = koinInject(),
) {
    val url = remember { session.block.value?.verificationUrl ?: YOUTUBE_HOME }
    val collected = remember { VerificationCookies() }
    val cookieManager = remember { CookieManager.getInstance() }
    DisposableEffect(session) {
        onDispose {
            collectCookies(cookieManager, collected, url = null)
            collected.header()?.let(session::onVerified)
        }
    }
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.verification_explanation),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = onDone) { Text(stringResource(R.string.verification_done)) }
        }
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context -> verificationWebView(context, url, cookieManager, collected) },
            onRelease = { webView ->
                // Unloads YouTube, which would otherwise keep playing in the background.
                webView.loadUrl(BLANK_PAGE)
                webView.destroy()
            },
        )
    }
}

@SuppressLint("SetJavaScriptEnabled") // YouTube's captcha needs JavaScript.
private fun verificationWebView(
    context: Context,
    url: String,
    cookieManager: CookieManager,
    collected: VerificationCookies,
): WebView =
    WebView(context).apply {
        settings.javaScriptEnabled = true
        settings.userAgentString = YouTubeSession.USER_AGENT
        // A clean start: only the cookies of this check are kept.
        clearCache(true)
        clearHistory()
        cookieManager.removeAllCookies(null)
        webViewClient =
            object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest,
                ): Boolean {
                    collectCookies(cookieManager, collected, request.url.toString())
                    return false
                }

                override fun onPageStarted(
                    view: WebView,
                    url: String?,
                    favicon: Bitmap?,
                ) {
                    collectCookies(cookieManager, collected, url)
                }

                override fun onPageFinished(
                    view: WebView,
                    url: String?,
                ) {
                    collectCookies(cookieManager, collected, url)
                }
            }
        loadUrl(url)
    }

private fun collectCookies(
    cookieManager: CookieManager,
    collected: VerificationCookies,
    url: String?,
) {
    collected.addFromUrl(url)
    url?.let { collected.addHeader(cookieManager.getCookie(it)) }
    COOKIE_ORIGINS.forEach { collected.addHeader(cookieManager.getCookie(it)) }
}

private const val YOUTUBE_HOME = "https://www.youtube.com/"
private const val BLANK_PAGE = "about:blank"
private val COOKIE_ORIGINS = listOf(YOUTUBE_HOME, "https://www.google.com/")
