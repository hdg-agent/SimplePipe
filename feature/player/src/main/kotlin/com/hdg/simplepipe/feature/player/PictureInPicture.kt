package com.hdg.simplepipe.feature.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.os.Build
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer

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
    DisposableEffect(activity, enabled, aspectRatio) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            activity.setPictureInPictureParams(pictureInPictureParams(aspectRatio, autoEnter = enabled))
        }
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                activity.setPictureInPictureParams(pictureInPictureParams(null, autoEnter = false))
            }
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

/** Shrinks the app to a picture-in-picture window now, e.g. from a button. */
internal fun Activity.enterPictureInPicture(aspectRatio: Float?) {
    runCatching { enterPictureInPictureMode(pictureInPictureParams(aspectRatio, autoEnter = false)) }
}

private fun pictureInPictureParams(
    aspectRatio: Float?,
    autoEnter: Boolean,
): PictureInPictureParams =
    PictureInPictureParams
        .Builder()
        .setAspectRatio(aspectRatio.toPictureInPictureRational())
        .apply { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setAutoEnterEnabled(autoEnter) }
        .build()

/** Android accepts ratios between 1:2.39 and 2.39:1. */
private fun Float?.toPictureInPictureRational(): Rational {
    val ratio = (this ?: DEFAULT_RATIO).coerceIn(MIN_RATIO, MAX_RATIO)
    return Rational((ratio * RATIO_SCALE).toInt(), RATIO_SCALE)
}

private const val DEFAULT_RATIO = 16f / 9f
private const val MIN_RATIO = 0.42f
private const val MAX_RATIO = 2.39f
private const val RATIO_SCALE = 10_000
