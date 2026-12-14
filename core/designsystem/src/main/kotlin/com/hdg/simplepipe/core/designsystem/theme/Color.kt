package com.hdg.simplepipe.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Brand palette, used when dynamic color (Android 12+) is unavailable or disabled.
// Seed: #3F51B5 (indigo), tonal values from the Material 3 tonal palette.
private val Indigo10 = Color(0xFF000F5C)
private val Indigo20 = Color(0xFF00218E)
private val Indigo30 = Color(0xFF2B3A9D)
private val Indigo40 = Color(0xFF4453B6)
private val Indigo80 = Color(0xFFBBC3FF)
private val Indigo90 = Color(0xFFDFE0FF)

private val Coral10 = Color(0xFF3B0907)
private val Coral20 = Color(0xFF5C1A15)
private val Coral30 = Color(0xFF7A2E28)
private val Coral40 = Color(0xFF99453D)
private val Coral80 = Color(0xFFFFB4AA)
private val Coral90 = Color(0xFFFFDAD5)

private val Neutral10 = Color(0xFF1B1B1F)
private val Neutral90 = Color(0xFFE4E1E6)
private val Neutral99 = Color(0xFFFFFBFF)

internal val LightColors: ColorScheme =
    lightColorScheme(
        primary = Indigo40,
        onPrimary = Color.White,
        primaryContainer = Indigo90,
        onPrimaryContainer = Indigo10,
        secondary = Coral40,
        onSecondary = Color.White,
        secondaryContainer = Coral90,
        onSecondaryContainer = Coral10,
        background = Neutral99,
        onBackground = Neutral10,
        surface = Neutral99,
        onSurface = Neutral10,
    )

internal val DarkColors: ColorScheme =
    darkColorScheme(
        primary = Indigo80,
        onPrimary = Indigo20,
        primaryContainer = Indigo30,
        onPrimaryContainer = Indigo90,
        secondary = Coral80,
        onSecondary = Coral20,
        secondaryContainer = Coral30,
        onSecondaryContainer = Coral90,
        background = Neutral10,
        onBackground = Neutral90,
        surface = Neutral10,
        onSurface = Neutral90,
    )
