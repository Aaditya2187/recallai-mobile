package ai.recallai.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object RecallColors {
    val Background = Color(0xFF06040D)
    val BackgroundMid = Color(0xFF0E0A1A)
    val Surface = Color(0xFF16122A)
    val SurfaceElevated = Color(0xFF1E1835)
    val SurfaceHighlight = Color(0xFF2A2347)
    val Border = Color(0xFF3D3560)
    val BorderSubtle = Color(0xFF2A2540)

    val Accent = Color(0xFF8B5CF6)
    val AccentBright = Color(0xFFA78BFA)
    val AccentDim = Color(0xFF6D28D9)
    val AccentGlow = Color(0xFF4C1D95)

    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFFCBD5E1)
    val TextMuted = Color(0xFF94A3B8)
    val TextDim = Color(0xFF64748B)

    val Success = Color(0xFF34D399)
    val Warning = Color(0xFFFBBF24)
    val Error = Color(0xFFF87171)

    val NavBar = Color(0xFF100C1E)
    val RecordActive = Color(0xFFEF4444)
    val RecordIdle = Color(0xFF7C3AED)
}

private val RecallColorScheme = darkColorScheme(
    primary = RecallColors.Accent,
    onPrimary = Color.White,
    primaryContainer = RecallColors.AccentGlow,
    onPrimaryContainer = RecallColors.AccentBright,
    secondary = RecallColors.AccentBright,
    onSecondary = Color.White,
    background = RecallColors.Background,
    onBackground = RecallColors.TextPrimary,
    surface = RecallColors.Surface,
    onSurface = RecallColors.TextPrimary,
    surfaceVariant = RecallColors.SurfaceElevated,
    onSurfaceVariant = RecallColors.TextSecondary,
    outline = RecallColors.Border,
    outlineVariant = RecallColors.BorderSubtle,
    error = RecallColors.Error,
)

private val RecallTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        color = RecallColors.TextPrimary,
    ),
    headlineMedium = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.25).sp,
        color = RecallColors.TextPrimary,
    ),
    headlineSmall = TextStyle(
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        color = RecallColors.TextPrimary,
    ),
    titleLarge = TextStyle(
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold,
        color = RecallColors.TextPrimary,
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        color = RecallColors.TextPrimary,
    ),
    titleSmall = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = RecallColors.AccentBright,
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        color = RecallColors.TextSecondary,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = RecallColors.TextSecondary,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = RecallColors.TextMuted,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = RecallColors.TextMuted,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp,
        color = RecallColors.TextDim,
    ),
)

private val RecallShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun RecallTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RecallColorScheme,
        typography = RecallTypography,
        shapes = RecallShapes,
        content = content,
    )
}
