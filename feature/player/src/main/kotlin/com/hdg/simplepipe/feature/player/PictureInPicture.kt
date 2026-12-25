package com.hdg.simplepipe.feature.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.os.Build
import android.util.Log
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import kotlin.math.roundToInt

/** Whether the activity is shown in a picture-in-picture window. */
@Composable
fun rememberIsInPictureInPicture(): Boolean {
    val activity = LocalActivity.current as? ComponentActivity ?: return false
    var isInPictureInPicture by remember(activity) { mutableStateOf(activity.isInPictureInPictureMode) }
    DisposableEffect(activity) {
        val listener = Consumer<PictureInPictureModeChangedInfo> { isInPictureInPicture = it.isInPictureInPictureMode }
        activity.addOnPictureInPictureModeChangedListener(listener)
        onDispose { activity.removeOnPictureInPictureModeChangedListener(listener) }
    }
    return isInPictureInPicture
}

/**
 * While the player screen is shown and a video plays, leaving the app (home button or gesture)
 * shrinks it to a picture-in-picture window: automatically on Android 12+, from the
 * user-leave hint before.
 */
@Composable
internal fun PictureInPictureEffect(
    enabled: Boolean,
    aspectRatio: Float?,
) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    val currentEnabled by rememberUpdatedState(enabled)
    val currentRatio by rememberUpdatedState(aspectRatio)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        PictureInPictureParamsEffect(enabled, aspectRatio.toPictureInPictureRational()) { autoEnter, ratio ->
            activity.updatePictureInPictureParams(autoEnter, ratio)
        }
    }
    DisposableEffect(activity) {
        val listener =
            Runnable {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && currentEnabled) {
                    activity.enterPictureInPicture(currentRatio)
                }
            }
        activity.addOnUserLeaveHintListener(listener)
        onDispose { activity.removeOnUserLeaveHintListener(listener) }
    }
}

/**
 * Calls [update] when [autoEnter] or [ratio] changes, then once with auto-enter off when the
 * player screen leaves. Pausing, buffering and seeking change [autoEnter] only: the ratio must
 * not go through a default value in between, because Android counts every ratio change and
 * refuses them beyond 60 per minute.
 */
@Composable
internal fun PictureInPictureParamsEffect(
    autoEnter: Boolean,
    ratio: Rational?,
    update: (autoEnter: Boolean, ratio: Rational?) -> Unit,
) {
    val currentUpdate by rememberUpdatedState(update)
    LaunchedEffect(autoEnter, ratio) { currentUpdate(autoEnter, ratio) }
    DisposableEffect(Unit) {
        onDispose { currentUpdate(false, null) }
    }
}

/**
 * A null [ratio] keeps the current one. Android throws when it refuses the parameters (too many
 * ratio changes, device without picture-in-picture): auto-enter is then set alone, so that at
 * worst the window has the previous video's shape.
 */
@RequiresApi(Build.VERSION_CODES.S)
private fun Activity.updatePictureInPictureParams(
    autoEnter: Boolean,
    ratio: Rational?,
) {
    try {
        setPictureInPictureParams(pictureInPictureParams(ratio, autoEnter))
    } catch (e: IllegalStateException) {
        Log.w(LOG_TAG, "Picture-in-picture parameters refused", e)
        if (ratio != null) updatePictureInPictureParams(autoEnter, ratio = null)
    }
}

/** Shrinks the app to a picture-in-picture window now, e.g. from a button. */
internal fun Activity.enterPictureInPicture(aspectRatio: Float?) {
    runCatching {
        enterPictureInPictureMode(pictureInPictureParams(aspectRatio.toPictureInPictureRational(), autoEnter = false))
    }
}

private fun pictureInPictureParams(
    ratio: Rational?,
    autoEnter: Boolean,
): PictureInPictureParams =
    PictureInPictureParams
        .Builder()
        .apply {
            if (ratio != null) setAspectRatio(ratio)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setAutoEnterEnabled(autoEnter)
        }.build()

/**
 * Rounded to 1/50, so that the qualities of one video, whose sizes differ by a pixel or so
 * (854x480 and 1920x1080), share one ratio. Android accepts ratios between 1:2.39 and 2.39:1.
 */
internal fun Float?.toPictureInPictureRational(): Rational? =
    this?.let { Rational((it * RATIO_SCALE).roundToInt().coerceIn(MIN_RATIO, MAX_RATIO), RATIO_SCALE) }

private const val RATIO_SCALE = 50
private const val MIN_RATIO = 21
private const val MAX_RATIO = 119
private const val LOG_TAG = "SimplePipe"
