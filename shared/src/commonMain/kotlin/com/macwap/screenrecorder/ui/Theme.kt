package com.macwap.screenrecorder.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.macwap.screenrecorder.model.ThemeMode

/** The colours that change between the light and the dark look. */
private data class Tones(
  val bg: Color,
  val surface: Color,
  val surfaceHigh: Color,
  val stroke: Color,
  val text: Color,
  val textDim: Color,
  val navBar: Color,
  val segmentOn: Color,
  val onSegmentOn: Color,
  val disabled: Color,
  val wash: Color,
  val washStrong: Color,
  val thumbOff: Color,
)

private val DarkTones = Tones(
  bg = Color(0xFF000000),
  surface = Color(0xFF171717),
  surfaceHigh = Color(0xFF262626),
  stroke = Color(0x1FFFFFFF),
  text = Color(0xFFFAFAFA),
  textDim = Color(0xFFA3A3A3),
  navBar = Color(0xF2171717),
  segmentOn = Color(0xFF454545),
  onSegmentOn = Color.White,
  disabled = Color(0xFF2A2A38),
  wash = Color(0x14FFFFFF),
  washStrong = Color(0x40FFFFFF),
  thumbOff = Color(0xFF8E8E8E),
)

private val LightTones = Tones(
  bg = Color(0xFFF2F2F7),
  surface = Color(0xFFFFFFFF),
  surfaceHigh = Color(0xFFE9E9EE),
  stroke = Color(0x14000000),
  text = Color(0xFF111114),
  textDim = Color(0xFF6B6B73),
  navBar = Color(0xF7FFFFFF),
  segmentOn = Color(0xFFFFFFFF),
  onSegmentOn = Color(0xFF111114),
  disabled = Color(0xFFD9D9E0),
  wash = Color(0x0D000000),
  washStrong = Color(0x1F000000),
  thumbOff = Color(0xFFFFFFFF),
)

/**
 * Colours for a One UI style look. The neutral colours follow the light or dark
 * look that [AppTheme] picks; brand colours stay the same in both.
 */
object Palette {
  private var tones by mutableStateOf(DarkTones)
  var isDark by mutableStateOf(true)
    private set

  internal fun use(dark: Boolean) {
    isDark = dark
    tones = if (dark) DarkTones else LightTones
  }

  val Bg: Color get() = tones.bg
  val BgTop: Color get() = tones.bg
  val Surface: Color get() = tones.surface
  val SurfaceHigh: Color get() = tones.surfaceHigh
  val Stroke: Color get() = tones.stroke
  val Text: Color get() = tones.text
  val TextDim: Color get() = tones.textDim
  /** The floating tab bar. */
  val NavBar: Color get() = tones.navBar
  /** The selected chip of a segmented control, and the text on it. */
  val SegmentOn: Color get() = tones.segmentOn
  val OnSegmentOn: Color get() = tones.onSegmentOn
  val Disabled: Color get() = tones.disabled
  /** A faint fill over the background, and a stronger one for active states. */
  val Wash: Color get() = tones.wash
  val WashStrong: Color get() = tones.washStrong
  val ThumbOff: Color get() = tones.thumbOff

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
  val Background: Brush get() = Brush.verticalGradient(listOf(BgTop, Bg, Bg))
}

private val AppTypography = Typography().let { t ->
  t.copy(
    headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
  )
}

@Composable
fun AppTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
  val dark = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
  }
  // Set before the content reads any colour, so the first frame is already right.
  if (Palette.isDark != dark) Palette.use(dark)
  val base = if (dark) darkColorScheme() else lightColorScheme()
  MaterialTheme(
    colorScheme = base.copy(
      primary = Palette.Accent,
      onPrimary = Color.White,
      secondary = Palette.Blue,
      background = Palette.Bg,
      surface = Palette.Surface,
      surfaceVariant = Palette.SurfaceHigh,
      onSurface = Palette.Text,
      onBackground = Palette.Text,
      onSurfaceVariant = Palette.TextDim,
      outline = Palette.Stroke,
      error = Color(0xFFFF453A),
    ),
    typography = AppTypography,
    content = content,
  )
}

val GradientTitle: TextStyle get() = TextStyle(
  color = Palette.Text,
  fontSize = 26.sp,
  fontWeight = FontWeight.SemiBold,
  letterSpacing = (-0.5).sp,
)
