package vn.xoaygioi.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.xoaygioi.R

/**
 * Hệ thống thiết kế Xoay Giỏi: chữ Be Vietnam Pro (thiết kế cho tiếng Việt, dấu rõ),
 * màu chàm (indigo) làm chủ đạo như icon, cam và xanh lá lấy từ màu sticker làm điểm nhấn,
 * góc bo lớn kiểu Material 3 Expressive, có giao diện sáng và tối theo hệ thống.
 */
val BeVietnamPro = FontFamily(
    Font(R.font.be_vietnam_pro_regular, FontWeight.Normal),
    Font(R.font.be_vietnam_pro_medium, FontWeight.Medium),
    Font(R.font.be_vietnam_pro_semibold, FontWeight.SemiBold),
    Font(R.font.be_vietnam_pro_bold, FontWeight.Bold),
    Font(R.font.be_vietnam_pro_extrabold, FontWeight.ExtraBold),
    Font(R.font.be_vietnam_pro_extrabold, FontWeight.Black),
)

private fun style(size: Int, line: Int, weight: FontWeight, spacing: Double = 0.0) = TextStyle(
    fontFamily = BeVietnamPro, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = spacing.sp,
)

val AppTypography = Typography(
    displayLarge = style(56, 64, FontWeight.ExtraBold, -1.0),
    displayMedium = style(44, 52, FontWeight.ExtraBold, -0.8),
    displaySmall = style(36, 44, FontWeight.ExtraBold, -0.6),
    headlineLarge = style(32, 40, FontWeight.ExtraBold, -0.6),
    headlineMedium = style(27, 36, FontWeight.ExtraBold, -0.5),
    headlineSmall = style(23, 31, FontWeight.Bold, -0.3),
    titleLarge = style(20, 28, FontWeight.Bold, -0.2),
    titleMedium = style(16, 23, FontWeight.Bold, -0.1),
    titleSmall = style(14, 20, FontWeight.SemiBold),
    bodyLarge = style(16, 24, FontWeight.Normal),
    bodyMedium = style(14, 21, FontWeight.Normal),
    bodySmall = style(12, 18, FontWeight.Normal),
    labelLarge = style(14, 20, FontWeight.SemiBold),
    labelMedium = style(12, 16, FontWeight.SemiBold, 0.2),
    labelSmall = style(11, 15, FontWeight.SemiBold, 0.4),
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Bảng màu chính. Màu chàm khớp với nền icon; cam/xanh lá là màu sticker. */
object Palette {
    val Indigo = Color(0xFF3D4ED8)
    val IndigoDeep = Color(0xFF1C1F7A)
    val IndigoBright = Color(0xFF5266FF)
    val Orange = Color(0xFFFF7A1A)
    /** Cam đậm cho nút có chữ trắng (đủ tương phản). */
    val OrangeDeep = Color(0xFFE5640F)
    val Green = Color(0xFF12A36B)
    val Yellow = Color(0xFFFFD640)
    val Red = Color(0xFFE5484D)
}

val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF3D4ED8), onPrimary = Color.White,
    primaryContainer = Color(0xFFE2E6FF), onPrimaryContainer = Color(0xFF131A6E),
    inversePrimary = Color(0xFFB8C1FF),
    secondary = Color(0xFFD9620E), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE7D6), onSecondaryContainer = Color(0xFF5A2600),
    tertiary = Color(0xFF0E9461), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD5F5E6), onTertiaryContainer = Color(0xFF003D25),
    background = Color(0xFFF5F6FB), onBackground = Color(0xFF12152A),
    surface = Color(0xFFF5F6FB), onSurface = Color(0xFF12152A),
    surfaceVariant = Color(0xFFECEEF6), onSurfaceVariant = Color(0xFF5A6078),
    surfaceTint = Color(0xFF3D4ED8),
    surfaceBright = Color.White, surfaceDim = Color(0xFFE3E5EE),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF0F1F8), surfaceContainerHigh = Color(0xFFE9EBF4), surfaceContainerHighest = Color(0xFFE2E5F0),
    outline = Color(0xFFC3C8D9), outlineVariant = Color(0xFFE3E6F0),
    error = Color(0xFFD92D20), onError = Color.White,
    errorContainer = Color(0xFFFFE4E0), onErrorContainer = Color(0xFF5C0B05),
    inverseSurface = Color(0xFF242838), inverseOnSurface = Color(0xFFF1F2F8),
    scrim = Color.Black,
)

val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFAAB5FF), onPrimary = Color(0xFF13197A),
    primaryContainer = Color(0xFF2E3AA6), onPrimaryContainer = Color(0xFFE2E6FF),
    inversePrimary = Color(0xFF3D4ED8),
    secondary = Color(0xFFFFB27A), onSecondary = Color(0xFF4A1F00),
    secondaryContainer = Color(0xFF5E2B05), onSecondaryContainer = Color(0xFFFFDCC4),
    tertiary = Color(0xFF5EDDA4), onTertiary = Color(0xFF003822),
    tertiaryContainer = Color(0xFF0B4F33), onTertiaryContainer = Color(0xFFC6F7DE),
    background = Color(0xFF0E1118), onBackground = Color(0xFFE8EAF2),
    surface = Color(0xFF0E1118), onSurface = Color(0xFFE8EAF2),
    surfaceVariant = Color(0xFF232838), onSurfaceVariant = Color(0xFFA6ACBF),
    surfaceTint = Color(0xFFAAB5FF),
    surfaceBright = Color(0xFF2A3042), surfaceDim = Color(0xFF0E1118),
    surfaceContainerLowest = Color(0xFF0A0C12), surfaceContainerLow = Color(0xFF161A24),
    surfaceContainer = Color(0xFF1A1F2B), surfaceContainerHigh = Color(0xFF212736), surfaceContainerHighest = Color(0xFF2A3142),
    outline = Color(0xFF454C62), outlineVariant = Color(0xFF2A3042),
    error = Color(0xFFFF8A80), onError = Color(0xFF5C0B05),
    errorContainer = Color(0xFF5C1712), onErrorContainer = Color(0xFFFFDAD5),
    inverseSurface = Color(0xFFE8EAF2), inverseOnSurface = Color(0xFF1A1F2B),
    scrim = Color.Black,
)

/** Màu phụ không có trong ColorScheme của Material. */
@Immutable
data class ExtraColors(
    val dark: Boolean,
    /** Nền "sân khấu" phía sau khối 3D. */
    val stage: Brush,
    /** Thẻ nổi bật (hero) màu chàm như icon. */
    val hero: Brush,
    val cardBorder: Color,
    val success: Color,
    val warning: Color,
)

private val LightExtra = ExtraColors(
    dark = false,
    stage = Brush.verticalGradient(listOf(Color(0xFFF1F3FF), Color(0xFFE0E5FF))),
    hero = Brush.linearGradient(listOf(Color(0xFF5266FF), Color(0xFF3341D6), Color(0xFF1C1F7A))),
    cardBorder = Color(0xFFE6E8F2),
    success = Color(0xFF0E9461),
    warning = Color(0xFFD9620E),
)

private val DarkExtra = ExtraColors(
    dark = true,
    stage = Brush.verticalGradient(listOf(Color(0xFF1D2338), Color(0xFF131826))),
    hero = Brush.linearGradient(listOf(Color(0xFF4A5CF0), Color(0xFF2E3AB8), Color(0xFF181B66))),
    cardBorder = Color(0xFF262C3D),
    success = Color(0xFF5EDDA4),
    warning = Color(0xFFFFB27A),
)

val LocalExtraColors = staticCompositionLocalOf { LightExtra }

object Xg {
    val extra: ExtraColors @Composable get() = LocalExtraColors.current
}

/** Giữ tên cũ cho chỗ cần một ColorScheme cố định (màn tự kiểm tra). */
val AppColors: ColorScheme get() = LightColors

@Composable
fun XoayTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalExtraColors provides if (dark) DarkExtra else LightExtra) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
