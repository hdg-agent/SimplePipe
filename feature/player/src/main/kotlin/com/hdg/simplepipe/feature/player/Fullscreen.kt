package com.hdg.simplepipe.feature.player

import android.content.Context
import android.content.pm.ActivityInfo
import android.provider.Settings
import android.view.OrientationEventListener
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * The fullscreen button: the player is fullscreen in landscape, so the button turns the screen.
 *
 * Like other players, the button locks the orientation it asks for. With auto-rotate on, the
 * lock is released once the device is physically held that way, so that turning the device
 * enters or leaves fullscreen again. With auto-rotate off, the lock stays until the player
 * leaves the screen. Returns the action to run on a press, or null without an activity.
 */
@Composable
internal fun rememberFullscreenToggle(isFullscreen: Boolean): (() -> Unit)? {
    val activity = LocalActivity.current ?: return null
    val context = LocalContext.current
    var lock by rememberSaveable { mutableStateOf<Int?>(null) }
    DisposableEffect(activity, lock) {
        val target = lock
        val listener =
            if (target != null) {
                activity.requestedOrientation = target
                if (context.isAutoRotateOn()) {
                    ReleaseWhenHeld(context, target) { lock = null }.apply { enable() }
                } else {
                    null
                }
            } else {
                null
            }
        onDispose {
            listener?.disable()
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    return {
        lock =
            if (isFullscreen) {
                ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
    }
}

private fun Context.isAutoRotateOn(): Boolean =
    Settings.System.getInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1

/** Calls [onHeld] once the device is held in the orientation that [target] locks. */
private class ReleaseWhenHeld(
    context: Context,
    private val target: Int,
    private val onHeld: () -> Unit,
) : OrientationEventListener(context) {
    override fun onOrientationChanged(degrees: Int) {
        if (degrees == ORIENTATION_UNKNOWN) return
        val portrait = degrees <= ANGLE_TOLERANCE || degrees >= FULL_TURN - ANGLE_TOLERANCE
        val landscape =
            degrees in (QUARTER_TURN - ANGLE_TOLERANCE)..(QUARTER_TURN + ANGLE_TOLERANCE) ||
                degrees in (FULL_TURN - QUARTER_TURN - ANGLE_TOLERANCE)..(FULL_TURN - QUARTER_TURN + ANGLE_TOLERANCE)
        val held =
            when (target) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE -> landscape
                else -> portrait
            }
        if (held) {
            disable()
            onHeld()
        }
    }

    private companion object {
        const val ANGLE_TOLERANCE = 20
        const val QUARTER_TURN = 90
        const val FULL_TURN = 360
    }
}
