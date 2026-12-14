package com.met.lovelocket.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.met.lovelocket.R

/** Warm darkroom palette: near-black ink, cream type, one honey accent. */
object Palette {
    val Ink = Color(0xFF141110)
    val Ink2 = Color(0xFF1E1A18)
    val Ink3 = Color(0xFF2A2421)
    val Line = Color(0xFF3B332E)
    val Cream = Color(0xFFF4ECE1)
    val Muted = Color(0xFFA2958A)
    val Honey = Color(0xFFF2B24B)
    val OnHoney = Color(0xFF2B1C04)
    val Coral = Color(0xFFFF8A78)
    val Scrim = Color(0x8C000000)
}

val Figtree = FontFamily(
    Font(R.font.figtree, FontWeight.Normal),
    Font(R.font.figtree, FontWeight.Medium),
    Font(R.font.figtree, FontWeight.SemiBold),
    Font(R.font.figtree, FontWeight.Bold),
)

val Serif = FontFamily(
    Font(R.font.instrument_serif, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.instrument_serif_italic, FontWeight.Normal, FontStyle.Italic),
)

private val type = Typography(
    displayLarge = TextStyle(fontFamily = Serif, fontSize = 50.sp, lineHeight = 52.sp, letterSpacing = (-0.01).em),
    headlineLarge = TextStyle(fontFamily = Serif, fontSize = 40.sp, lineHeight = 44.sp),
    headlineMedium = TextStyle(fontFamily = Serif, fontSize = 32.sp, lineHeight = 36.sp),
    headlineSmall = TextStyle(fontFamily = Serif, fontSize = 26.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = Figtree, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Figtree, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Figtree, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(
        fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 11.sp,
        lineHeight = 14.sp, letterSpacing = 0.12.em,
    ),
)

private val colors = darkColorScheme(
    primary = Palette.Honey,
    onPrimary = Palette.OnHoney,
    background = Palette.Ink,
    onBackground = Palette.Cream,
    surface = Palette.Ink,
    onSurface = Palette.Cream,
    surfaceVariant = Palette.Ink3,
    onSurfaceVariant = Palette.Muted,
    surfaceContainerLowest = Palette.Ink,
    surfaceContainerLow = Palette.Ink2,
    surfaceContainer = Palette.Ink2,
    surfaceContainerHigh = Palette.Ink3,
    surfaceContainerHighest = Palette.Ink3,
    outline = Palette.Line,
    outlineVariant = Palette.Line,
    error = Palette.Coral,
    onError = Palette.Ink,
)

@Composable
fun LoveTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = type, content = content)
}
