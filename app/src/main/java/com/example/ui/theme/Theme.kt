package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RetroSigmaColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = VoidBackground,
    primaryContainer = DeepViolet,
    onPrimaryContainer = ChromeWhite,
    secondary = NeonMagenta,
    onSecondary = VoidBackground,
    secondaryContainer = ColorTokens.MagentaContainer,
    onSecondaryContainer = ChromeWhite,
    tertiary = NeonViolet,
    onTertiary = ChromeWhite,
    background = VoidBackground,
    onBackground = ChromeWhite,
    surface = DeepIndigoSurface,
    onSurface = ChromeWhite,
    surfaceVariant = ElevatedSurface,
    onSurfaceVariant = MutedLavender,
    outline = SubtleOutline,
    outlineVariant = ColorTokens.OutlineFaint,
    error = BroadcastError,
    onError = VoidBackground,
)

private object ColorTokens {
    val MagentaContainer = androidx.compose.ui.graphics.Color(0xFF421232)
    val OutlineFaint = androidx.compose.ui.graphics.Color(0x1FFFFFFF)
}

val RetroSigmaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun RetroSigmaTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = RetroSigmaColorScheme,
        typography = RetroSigmaTypography,
        shapes = RetroSigmaShapes,
        content = content,
    )
}
