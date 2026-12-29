package com.pixoapp.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PixoDarkColorScheme = darkColorScheme(
    primary = PixoBlue,
    secondary = PixoViolet,
    tertiary = PixoTeal,
    background = PixoNight,
    surface = PixoSurfaceDark,
    surfaceVariant = PixoSurfaceVariantDark,
    outline = PixoOutlineDark,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = PixoTextLight,
    onSurface = PixoTextLight,
)

private val PixoLightColorScheme = lightColorScheme(
    primary = Color(0xFF2563EB),
    secondary = PixoViolet,
    tertiary = PixoTeal,
    background = PixoDay,
    surface = PixoSurfaceLight,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = PixoTextDark,
    onSurface = PixoTextDark,
)

@Composable
fun PixoGITheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) PixoDarkColorScheme else PixoLightColorScheme,
        content = content,
    )
}
