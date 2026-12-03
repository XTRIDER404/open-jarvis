package com.openjarvis.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object VoidColor {
    val Void = Color(0xFF05050A)
    val Void950 = Color(0xFF05050A)
    val Void900 = Color(0xFF0B0B14)
    val Void800 = Color(0xFF12121D)
    val Void700 = Color(0xFF1A1A28)
    val Void600 = Color(0xFF242436)
    val Violet = Color(0xFF8B5CF6)
    val VioletDim = Color(0xFF4C2F96)
    val Cyan = Color(0xFF22D3EE)
    val Green = Color(0xFF22C55E)
    val Red = Color(0xFFEF4444)
    val Amber = Color(0xFFF59E0B)
    val TextPrimary = Color(0xFFF1F1F8)
    val TextSecondary = Color(0xFFA1A1B5)
    val TextDisabled = Color(0xFF5B5B70)
    val BorderSubtle = Color(0xFF23232F)
    val BorderGlow = Color(0xFF6D4AE0)
}

@Composable
fun OpenJarvisTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = VoidColor.Violet,
        secondary = VoidColor.Cyan,
        background = VoidColor.Void,
        surface = VoidColor.Void,
        error = VoidColor.Red,
        onPrimary = Color.White,
        onBackground = VoidColor.TextPrimary,
        onSurface = VoidColor.TextPrimary
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
