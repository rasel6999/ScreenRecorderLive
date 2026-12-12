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

/** Colours for a One UI style dark look: true black, soft grey cards, blue for choices. */
object Palette {
  val Bg = Color(0xFF000000)
  val BgTop = Color(0xFF000000)
  val Surface = Color(0xFF171717)
  val SurfaceHigh = Color(0xFF262626)
  val Stroke = Color(0x1FFFFFFF)
  val Text = Color(0xFFFAFAFA)
  val TextDim = Color(0xFFA3A3A3)
  /** One UI's blue, used for selected choices, switches and values. */
  val Blue = Color(0xFF3E91FF)
  val Accent = Color(0xFFF2453D)
  val AccentEnd = Color(0xFFFF6A50)
  val Violet = Color(0xFF8B5CF6)
  val Green = Color(0xFF2FBF71)
  val Amber = Color(0xFFF5A524)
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
      secondary = Palette.Blue,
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
  color = Color.White,
  fontSize = 26.sp,
  fontWeight = FontWeight.SemiBold,
  letterSpacing = (-0.5).sp,
)
