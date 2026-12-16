package com.hdg.simplepipe.feature.player

import android.view.TextureView
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import kotlinx.coroutines.delay

/**
 * Ambient mode: a soft glow in the colors of the video around it, in the bars that a video which
 * does not fill its area leaves, and below the video in portrait. The glow is a tiny copy of the
 * current frame (16 × 9 pixels), taken about once a second while the video plays, scaled up with
 * bilinear filtering and blurred: it follows the video without costing a frame's worth of work.
 */
@Stable
internal class AmbientState {
    var frame: ImageBitmap? by mutableStateOf(null)
}

@Composable
internal fun rememberAmbientState(): AmbientState = remember { AmbientState() }

/**
 * The video on a [TextureView], whose frames can be read back, unlike a SurfaceView's. Used only
 * in ambient mode: a SurfaceView is cheaper and is used otherwise.
 */
@Composable
internal fun AmbientPlayerSurface(
    player: Player,
    ambient: AmbientState,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    var textureView by remember { mutableStateOf<TextureView?>(null) }
    AndroidView(factory = { context -> TextureView(context).also { textureView = it } }, modifier = modifier)
    val view = textureView ?: return
    DisposableEffect(player, view) {
        player.setVideoTextureView(view)
        onDispose { player.clearVideoTextureView(view) }
    }
    LaunchedEffect(view, isPlaying) {
        // One sample when paused (after a seek, for instance), then one a second while playing.
        do {
            delay(SAMPLE_INTERVAL_MS)
            if (view.isAvailable) {
                view
                    .getBitmap(
                        SAMPLE_WIDTH,
                        SAMPLE_HEIGHT,
                    )?.let { ambient.frame = it.asImageBitmap() }
            }
        } while (isPlaying)
    }
}

/** The glow itself, filling [modifier]'s bounds; nothing before the first sample. */
@Composable
internal fun AmbientGlow(
    ambient: AmbientState,
    modifier: Modifier = Modifier,
) {
    val frame = ambient.frame ?: return
    Crossfade(
        targetState = frame,
        animationSpec = tween(CROSSFADE_MS),
        modifier = modifier,
        label = "ambient",
    ) { image ->
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            filterQuality = FilterQuality.Low,
            alpha = GLOW_ALPHA,
            modifier = Modifier.fillMaxSize().blur(GLOW_BLUR),
        )
    }
}

/** The glow under the video in portrait, fading into the page. */
@Composable
internal fun AmbientHalo(
    ambient: AmbientState,
    modifier: Modifier = Modifier,
) {
    AmbientGlow(
        ambient = ambient,
        modifier =
            modifier
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(listOf(Color.Black, Color.Transparent)),
                        blendMode = BlendMode.DstIn,
                    )
                },
    )
}

private const val SAMPLE_WIDTH = 16
private const val SAMPLE_HEIGHT = 9
private const val SAMPLE_INTERVAL_MS = 1_000L
private const val CROSSFADE_MS = 800
private const val GLOW_ALPHA = 0.7f
private val GLOW_BLUR = 32.dp
