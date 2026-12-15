package com.hdg.simplepipe.feature.player

import android.view.accessibility.CaptioningManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.core.content.getSystemService
import androidx.media3.common.text.Cue

/**
 * The current subtitle lines, at the size chosen in the system's caption settings
 * (Accessibility > Caption preferences).
 */
@Composable
internal fun Subtitles(
    cues: List<Cue>,
    modifier: Modifier = Modifier,
) {
    val text = cues.mapNotNull { it.text?.toString()?.takeIf(String::isNotBlank) }.joinToString("\n")
    if (text.isEmpty()) return
    val context = LocalContext.current
    val fontScale = remember(context) { context.getSystemService<CaptioningManager>()?.fontScale ?: 1f }
    val style = MaterialTheme.typography.titleMedium
    Text(
        text = text,
        color = Color.White,
        textAlign = TextAlign.Center,
        style =
            style.copy(
                fontSize = style.fontSize * fontScale,
                lineHeight = if (style.lineHeight.isSpecified) style.lineHeight * fontScale else style.lineHeight,
            ),
        modifier =
            modifier
                .background(Color.Black.copy(alpha = BACKGROUND_ALPHA))
                .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

private const val BACKGROUND_ALPHA = 0.7f
