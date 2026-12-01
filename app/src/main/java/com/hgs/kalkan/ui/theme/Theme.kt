package com.hgs.kalkan.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Teal = Color(0xFF2DD4BF)
val TealDark = Color(0xFF14B8A6)
val Background = Color(0xFF0B0E13)
val Surface = Color(0xFF151A22)
val SurfaceHigh = Color(0xFF1D242F)
val OnSurface = Color(0xFFE6EAF0)
val OnSurfaceDim = Color(0xFF9AA4B2)

val StatusGreen = Color(0xFF4ADE80)
val StatusYellow = Color(0xFFFACC15)
val StatusRed = Color(0xFFF87171)

private val DarkColors = darkColorScheme(
    primary = Teal,
    onPrimary = Color(0xFF00201B),
    primaryContainer = TealDark,
    onPrimaryContainer = Color(0xFF00201B),
    secondary = Color(0xFF7DD3FC),
    onSecondary = Color(0xFF00222F),
    background = Background,
    onBackground = OnSurface,
    surface = Surface,
    onSurface = OnSurface,
    surfaceVariant = SurfaceHigh,
    onSurfaceVariant = OnSurfaceDim,
    error = StatusRed,
    outline = Color(0xFF2A3340)
)

@Composable
fun HGSKalkanTheme(content: @Composable () -> Unit) {
    // Uygulama koyu tema ağırlıklı tasarlandı; her zaman koyu şema kullanılır.
    isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
