package com.hackqing.scale.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

// Material 3 baseline seeded from hackqing's accent (green); dynamic color on Android 12+.
private val LightScheme = lightColorScheme(
    primary = Color(0xFF00695B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF74F8E5),
    onPrimaryContainer = Color(0xFF00201C),
    background = Color(0xFFFAFDFB),
    surface = Color(0xFFFAFDFB),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF37D6A3),
    onPrimary = Color(0xFF00382E),
    primaryContainer = Color(0xFF005143),
    onPrimaryContainer = Color(0xFF74F8E5),
    background = Color(0xFF101418),
    surface = Color(0xFF1B2129),
)

@Composable
fun HackqingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkScheme
        else -> LightScheme
    }
    val layeredScheme = colorScheme.copy(
        background = lerp(colorScheme.background, colorScheme.primary, 0.04f),
        surface = lerp(colorScheme.surface, colorScheme.primary, 0.03f),
        surfaceContainerLow = lerp(colorScheme.surfaceContainerLow, colorScheme.primaryContainer, 0.06f),
        surfaceContainer = lerp(colorScheme.surfaceContainer, colorScheme.primaryContainer, 0.10f),
    )
    MaterialTheme(
        colorScheme = layeredScheme,
        typography = HackqingTypography,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(4.dp),
            small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(12.dp),
            large = RoundedCornerShape(16.dp),
            extraLarge = RoundedCornerShape(28.dp),
        ),
        content = content,
    )
}
