package com.macwap.screenrecorder.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Colours for the dark, premium look. */
object Palette {
  val Bg = Color(0xFF0B0B12)
  val BgTop = Color(0xFF1A1030)
  val Surface = Color(0xFF15151F)
  val SurfaceHigh = Color(0xFF1E1E2B)
  val Stroke = Color(0x22FFFFFF)
  val Text = Color(0xFFF5F5FA)
  val TextDim = Color(0xFF9A9AB0)
  val Accent = Color(0xFFFF4D6D)
  val AccentEnd = Color(0xFFFF8E53)
  val Violet = Color(0xFF8B5CF6)
  val Green = Color(0xFF22C55E)
  val Amber = Color(0xFFF59E0B)
  val YouTube = Color(0xFFFF0033)
  val Facebook = Color(0xFF1877F2)

  val AccentBrush = Brush.linearGradient(listOf(Accent, AccentEnd))
  val VioletBrush = Brush.linearGradient(listOf(Violet, Color(0xFF6366F1)))
  val Background = Brush.verticalGradient(listOf(BgTop, Bg, Bg))
}

private val AppTypography = Typography().let { t ->
  t.copy(
    headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
  )
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = darkColorScheme(
      primary = Palette.Accent,
      onPrimary = Color.White,
      secondary = Palette.Violet,
      background = Palette.Bg,
      surface = Palette.Surface,
      surfaceVariant = Palette.SurfaceHigh,
      onSurface = Palette.Text,
      onSurfaceVariant = Palette.TextDim,
      outline = Palette.Stroke,
      error = Color(0xFFFF453A),
    ),
    typography = AppTypography,
    content = content,
  )
}

val GradientTitle = TextStyle(
  brush = Brush.linearGradient(listOf(Color.White, Color(0xFFFFB4C2))),
  fontSize = 26.sp,
  fontWeight = FontWeight.ExtraBold,
  letterSpacing = (-0.5).sp,
)
