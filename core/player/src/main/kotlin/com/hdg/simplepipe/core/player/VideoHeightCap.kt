package com.hdg.simplepipe.core.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import androidx.core.content.getSystemService
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import com.hdg.simplepipe.core.data.settings.SettingsRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * The highest video height the player may choose by itself: the user's limit for the current
 * network, metered (mobile data) or not. Null means no limit.
 */
internal fun videoHeightCap(
    context: Context,
    settings: SettingsRepository,
): Flow<Int?> =
    combine(context.isNetworkMetered(), settings.settings) { metered, current ->
        if (metered) current.maxVideoHeightMetered else current.maxVideoHeightUnmetered
    }.distinctUntilChanged()

/** Whether the default network is metered; unknown or no network counts as metered. */
private fun Context.isNetworkMetered(): Flow<Boolean> =
    callbackFlow {
        val connectivity = checkNotNull(getSystemService<ConnectivityManager>())
        val callback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(
                    network: Network,
                    capabilities: NetworkCapabilities,
                ) {
                    trySend(capabilities.isMetered())
                }

                override fun onLost(network: Network) {
                    trySend(true)
                }
            }
        trySend(connectivity.isActiveNetworkMetered)
        connectivity.registerDefaultNetworkCallback(callback)
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }.conflate().distinctUntilChanged()

private fun NetworkCapabilities.isMetered(): Boolean {
    val temporarilyUnmetered =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            hasCapability(NetworkCapabilities.NET_CAPABILITY_TEMPORARILY_NOT_METERED)
    return !hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) && !temporarilyUnmetered
}

/**
 * Applies the height cap while the player is in automatic quality (no minimum height). A
 * quality the user fixed (equal minimum and maximum, see the player's settings sheet) is kept:
 * the cap only bounds the player's own choices. Runs on the player's application thread.
 */
internal class VideoHeightCapper(
    private val player: Player,
) : Player.Listener {
    private var cap: Int? = null

    fun update(cap: Int?) {
        this.cap = cap
        apply()
    }

    /** Re-applies the cap when the screens switch back to automatic quality. */
    override fun onTrackSelectionParametersChanged(parameters: TrackSelectionParameters) {
        apply()
    }

    private fun apply() {
        val current = player.trackSelectionParameters
        val capped = current.withAutomaticMaxHeight(cap)
        if (capped != current) player.trackSelectionParameters = capped
    }
}

/** Bounds automatic quality to [maxHeight] (null for none); a fixed quality is returned as is. */
internal fun TrackSelectionParameters.withAutomaticMaxHeight(maxHeight: Int?): TrackSelectionParameters {
    val fixed = minVideoHeight > 0
    val target = maxHeight ?: Int.MAX_VALUE
    return if (fixed || maxVideoHeight == target) this else buildUpon().setMaxVideoSize(maxVideoWidth, target).build()
}
