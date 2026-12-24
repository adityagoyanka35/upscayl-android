package com.upscayl.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val UpscaylSlate950 = Color(0xFF0B0F19)
val UpscaylSlate900 = Color(0xFF111827)
val UpscaylSlate800 = Color(0xFF1E293B)
val UpscaylSlate700 = Color(0xFF334155)
val UpscaylIndigo = Color(0xFF6366F1)
val UpscaylCyan = Color(0xFF22D3EE)
val UpscaylEmerald = Color(0xFF10B981)
val UpscaylRose = Color(0xFFF43F5E)

private val UpscaylDarkColorScheme = darkColorScheme(
    primary = UpscaylIndigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF312E81),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = UpscaylCyan,
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF164E63),
    onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = UpscaylEmerald,
    background = UpscaylSlate950,
    onBackground = Color(0xFFF1F5F9),
    surface = UpscaylSlate900,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = UpscaylSlate800,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = UpscaylSlate700,
    error = UpscaylRose,
    onError = Color.White
)

@Composable
fun UpscaylTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = UpscaylDarkColorScheme,
        content = content
    )
}
