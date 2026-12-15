package com.ghonem.iptv.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Gold = Color(0xFFF2C14E)
val GoldDeep = Color(0xFFC9992B)
val NightBlue = Color(0xFF0B1B33)
val AppBg = Color(0xFF06090F)
val SurfaceOne = Color(0xFF101826)
val SurfaceTwo = Color(0xFF18222F)
val TextMain = Color(0xFFF3F5F8)
val TextDim = Color(0xFF97A3B6)

private val scheme = darkColorScheme(
    primary = Gold,
    onPrimary = Color(0xFF201800),
    primaryContainer = GoldDeep,
    onPrimaryContainer = Color(0xFF201800),
    secondary = NightBlue,
    onSecondary = TextMain,
    background = AppBg,
    onBackground = TextMain,
    surface = SurfaceOne,
    onSurface = TextMain,
    surfaceVariant = SurfaceTwo,
    onSurfaceVariant = TextDim,
    outline = Color(0xFF2A3646),
    error = Color(0xFFFF7B72)
)

@Composable
fun GhonemTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
