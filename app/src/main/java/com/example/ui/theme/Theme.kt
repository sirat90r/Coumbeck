package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class ComebackColors(
    val background: Color,
    val card: Color,
    val ink: Color,
    val muted: Color,
    val green: Color,
    val gold: Color,
    val red: Color,
    val lightRed: Color,
    val softGreen: Color,
    val track: Color,
    val greyRing: Color,
    val isDark: Boolean
)

val LocalComebackColors = staticCompositionLocalOf {
    ComebackColors(
        background = CreamBackground,
        card = CardWhite,
        ink = InkText,
        muted = MutedText,
        green = DeepGreen,
        gold = AccentGold,
        red = AlertRed,
        lightRed = LightRedSurface,
        softGreen = SoftGreenSurface,
        track = TrackColor,
        greyRing = SoftGreyRing,
        isDark = false
    )
}

private val LightScheme = lightColorScheme(
    primary = DeepGreen,
    onPrimary = Color.White,
    secondary = AccentGold,
    onSecondary = Color.White,
    error = AlertRed,
    onError = Color.White,
    background = CreamBackground,
    onBackground = InkText,
    surface = CardWhite,
    onSurface = InkText,
    surfaceVariant = TrackColor,
    onSurfaceVariant = MutedText
)

private val DarkScheme = darkColorScheme(
    primary = DeepGreen,
    onPrimary = Color.White,
    secondary = AccentGold,
    onSecondary = Color.White,
    error = AlertRed,
    onError = Color.White,
    background = DarkCharcoal,
    onBackground = DarkInk,
    surface = DarkCard,
    onSurface = DarkInk,
    surfaceVariant = DarkTrack,
    onSurfaceVariant = DarkMuted
)

private val ComebackShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp)
)

@Composable
fun ComebackTheme(
    themeMode: String = "system",
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    val customColors = if (isDark) {
        ComebackColors(
            background = DarkCharcoal,
            card = DarkCard,
            ink = DarkInk,
            muted = DarkMuted,
            green = DeepGreen,
            gold = AccentGold,
            red = AlertRed,
            lightRed = DarkLightRed,
            softGreen = DarkSoftGreen,
            track = DarkTrack,
            greyRing = SoftGreyRing,
            isDark = true
        )
    } else {
        ComebackColors(
            background = CreamBackground,
            card = CardWhite,
            ink = InkText,
            muted = MutedText,
            green = DeepGreen,
            gold = AccentGold,
            red = AlertRed,
            lightRed = LightRedSurface,
            softGreen = SoftGreenSurface,
            track = TrackColor,
            greyRing = SoftGreyRing,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalComebackColors provides customColors) {
        MaterialTheme(
            colorScheme = if (isDark) DarkScheme else LightScheme,
            typography = ComebackTypography,
            shapes = ComebackShapes,
            content = content
        )
    }
}
