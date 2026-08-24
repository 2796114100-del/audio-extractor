package com.audioextractor.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// 品牌渐变：紫罗兰 → 青蓝
val GradientViolet = Color(0xFF7C4DFF)
val GradientCyan = Color(0xFF22D3EE)
val AccentGradient = Brush.linearGradient(listOf(GradientViolet, GradientCyan))
val BackgroundDeep = Color(0xFF0E1116)
val SurfaceDark = Color(0xFF161B24)
val SurfaceDarkVariant = Color(0xFF1E2530)
val TextPrimary = Color(0xFFE8EAF0)
val TextSecondary = Color(0xFF9AA4B5)

private val DarkColors = darkColorScheme(
    primary = GradientViolet,
    secondary = GradientCyan,
    background = BackgroundDeep,
    surface = SurfaceDark,
    surfaceVariant = SurfaceDarkVariant,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
    onPrimary = Color.White,
    outline = Color(0xFF2A3240),
)

@Composable
fun AudioExtractorTheme(content: @Composable () -> Unit) {
    // 始终深色主题（产品定位睡前场景）
    MaterialTheme(
        colorScheme = DarkColors,
        typography = androidx.compose.material3.Typography(),
        content = content,
    )
}
