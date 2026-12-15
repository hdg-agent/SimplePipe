package com.hdg.simplepipe.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Brand color schemes, used when dynamic color (Android 12+) is unavailable or disabled.
// Generated with Material Color Utilities from the logo's red, #FF0033:
// - primary and tertiary roles from SchemeFidelity, which keeps the primary container close
//   to the logo's red;
// - secondary and neutral roles (surfaces, background, outlines, inverse, error) from
//   SchemeTonalSpot, whose muted tones keep thumbnails, not the chrome, in the foreground
//   and keep selected rows (secondary container) readable.
// To regenerate: docs/brand/color-scheme.mjs.

internal val LightColors: ColorScheme =
    lightColorScheme(
        primary = Color(0xFFBB0022),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFE9002E),
        onPrimaryContainer = Color(0xFFFFFBFF),
        inversePrimary = Color(0xFFFFB3AF),
        secondary = Color(0xFF775654),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFDAD8),
        onSecondaryContainer = Color(0xFF5D3F3E),
        tertiary = Color(0xFF006579),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFF008098),
        onTertiaryContainer = Color(0xFFF9FDFF),
        background = Color(0xFFFFF8F7),
        onBackground = Color(0xFF231919),
        surface = Color(0xFFFFF8F7),
        onSurface = Color(0xFF231919),
        surfaceVariant = Color(0xFFF4DDDC),
        onSurfaceVariant = Color(0xFF534342),
        surfaceTint = Color(0xFFBF0024),
        inverseSurface = Color(0xFF382E2D),
        inverseOnSurface = Color(0xFFFFEDEB),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF93000A),
        outline = Color(0xFF857372),
        outlineVariant = Color(0xFFD7C1C0),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFFFF8F7),
        surfaceDim = Color(0xFFE8D6D5),
        surfaceContainer = Color(0xFFFCEAE8),
        surfaceContainerHigh = Color(0xFFF6E4E3),
        surfaceContainerHighest = Color(0xFFF0DEDD),
        surfaceContainerLow = Color(0xFFFFF0EF),
        surfaceContainerLowest = Color(0xFFFFFFFF),
    )

internal val DarkColors: ColorScheme =
    darkColorScheme(
        primary = Color(0xFFFFB3AF),
        onPrimary = Color(0xFF68000E),
        primaryContainer = Color(0xFFFF5357),
        onPrimaryContainer = Color(0xFF380004),
        inversePrimary = Color(0xFFBF0024),
        secondary = Color(0xFFE7BDBA),
        onSecondary = Color(0xFF442928),
        secondaryContainer = Color(0xFF5D3F3E),
        onSecondaryContainer = Color(0xFFFFDAD8),
        tertiary = Color(0xFF6ED4F1),
        onTertiary = Color(0xFF003641),
        tertiaryContainer = Color(0xFF2B9DB9),
        onTertiaryContainer = Color(0xFF001A21),
        background = Color(0xFF1A1111),
        onBackground = Color(0xFFF0DEDD),
        surface = Color(0xFF1A1111),
        onSurface = Color(0xFFF0DEDD),
        surfaceVariant = Color(0xFF534342),
        onSurfaceVariant = Color(0xFFD7C1C0),
        surfaceTint = Color(0xFFFFB3AF),
        inverseSurface = Color(0xFFF0DEDD),
        inverseOnSurface = Color(0xFF382E2D),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFFA08C8B),
        outlineVariant = Color(0xFF534342),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF423736),
        surfaceDim = Color(0xFF1A1111),
        surfaceContainer = Color(0xFF271D1D),
        surfaceContainerHigh = Color(0xFF322827),
        surfaceContainerHighest = Color(0xFF3D3231),
        surfaceContainerLow = Color(0xFF231919),
        surfaceContainerLowest = Color(0xFF140C0C),
    )
