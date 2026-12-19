package com.hdg.simplepipe.core.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri

/**
 * Shares links and opens them outside SimplePipe, through Android's intents. Failures (no app
 * for the link, a refused intent) show a short message instead of crashing.
 */
object ExternalLinks {
    /** Opens Android's share sheet for [text], a link or a report; [title] is shown in its preview when given. */
    fun share(
        context: Context,
        text: String,
        title: String? = null,
    ) {
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                title?.takeIf(String::isNotBlank)?.let {
                    putExtra(Intent.EXTRA_SUBJECT, it)
                    putExtra(Intent.EXTRA_TITLE, it)
                }
            }
        // SimplePipe receives shared links itself: it is no target for what it shares.
        val chooser =
            Intent
                .createChooser(send, context.getString(R.string.ui_share_title))
                .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, ownComponents(context, send))
        if (!context.startSafely(chooser)) context.showNoApp()
    }

    /**
     * Opens [url] in the default browser. Android would otherwise give a YouTube link to the
     * app that claims YouTube's links (the YouTube app, or SimplePipe itself). Without a default
     * browser, the user chooses among the apps that open the link, SimplePipe left out.
     */
    fun openInBrowser(
        context: Context,
        url: String,
    ): Boolean {
        val view = Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
        val chooser =
            Intent
                .createChooser(view, null)
                .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, ownComponents(context, view))
        val opened =
            defaultBrowser(context)?.let { browser -> context.startSafely(Intent(view).setPackage(browser)) } == true ||
                context.startSafely(chooser)
        if (!opened) context.showNoApp()
        return opened
    }

    /** The package of the default browser, or null when the user has not chosen one. */
    private fun defaultBrowser(context: Context): String? {
        val probe =
            Intent(Intent.ACTION_VIEW, BROWSER_PROBE.toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
        val activity = context.packageManager.resolveDefault(probe)?.activityInfo ?: return null
        // Without a default, the system's resolver answers (package "android").
        return activity.packageName.takeUnless {
            it == SYSTEM_PACKAGE || it == context.packageName || activity.name.endsWith(RESOLVER_SUFFIX)
        }
    }

    private fun ownComponents(
        context: Context,
        intent: Intent,
    ): Array<ComponentName> =
        context.packageManager
            .queryActivities(intent)
            .mapNotNull { it.activityInfo }
            .filter { it.packageName == context.packageName }
            .map { ComponentName(it.packageName, it.name) }
            .toTypedArray()

    private fun Context.startSafely(intent: Intent): Boolean {
        if (findActivity() == null) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            // The target exists but does not accept intents from other apps.
            false
        }
    }

    private fun Context.showNoApp() {
        Toast.makeText(this, R.string.ui_no_browser, Toast.LENGTH_SHORT).show()
    }

    private tailrec fun Context.findActivity(): Activity? =
        when (this) {
            is Activity -> this
            is ContextWrapper -> baseContext.findActivity()
            else -> null
        }

    private fun PackageManager.resolveDefault(intent: Intent): ResolveInfo? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }

    private fun PackageManager.queryActivities(intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            queryIntentActivities(intent, 0)
        }

    private const val BROWSER_PROBE = "https://example.com/"
    private const val SYSTEM_PACKAGE = "android"
    private const val RESOLVER_SUFFIX = "ResolverActivity"
}

/**
 * Opens a link that the user tapped. The app provides one that opens YouTube links in
 * SimplePipe itself and any other link in the browser.
 */
fun interface LinkOpener {
    fun open(url: String)
}

/** The app's [LinkOpener]; null outside the app shell (previews, tests), where links open in the browser. */
val LocalLinkOpener = staticCompositionLocalOf<LinkOpener?> { null }

/** The app's [LinkOpener], or one that opens every link in the browser. */
@Composable
fun rememberLinkOpener(): LinkOpener {
    val provided = LocalLinkOpener.current
    val context = LocalContext.current
    return provided ?: remember(context) { LinkOpener { url -> ExternalLinks.openInBrowser(context, url) } }
}

/** "Share" and "Open in browser" buttons, for a screen's top bar. */
@Composable
fun LinkActions(
    url: String,
    title: String?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Row(modifier) {
        IconButton(onClick = { ExternalLinks.share(context, url, title) }) {
            Icon(painterResource(R.drawable.ic_share), contentDescription = stringResource(R.string.ui_share))
        }
        IconButton(onClick = { ExternalLinks.openInBrowser(context, url) }) {
            Icon(
                painterResource(R.drawable.ic_open_in_browser),
                contentDescription = stringResource(R.string.ui_open_in_browser),
            )
        }
    }
}
