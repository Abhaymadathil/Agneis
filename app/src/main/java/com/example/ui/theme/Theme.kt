package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary, // Bright clean teal
    secondary = DarkSecondary, // Slate 900
    background = DarkBackground, // Cosmic navy-black
    surface = DarkSurface, // Slate 800
    onPrimary = Color.Black,
    onSecondary = DarkText,
    onBackground = DarkText,
    onSurface = DarkText,
    primaryContainer = Color(0xFF1E293B),
    onPrimaryContainer = DarkText
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary, // Teal #006A6A
    secondary = LightBackground, // Soft grey background #F3F5F7
    background = LightBackground, // Soft grey #F3F5F7
    surface = LightSurface, // Pure crisp white #FFFFFF
    onPrimary = Color.White,
    onSecondary = LightText, // Dark slate text #0F172A
    onBackground = LightText,
    onSurface = LightText,
    primaryContainer = Color(0xFFCCE8E8), // Active soft teal container
    onPrimaryContainer = Color(0xFF002020)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false, // Disable dynamic colors to enforce the WhatsApp brand visual style
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
