package app.baixador

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Violet = Color(0xFF7C3AED)
val VioletDeep = Color(0xFF5B21B6)
val Purple = Color(0xFFA855F7)
val Pink = Color(0xFFEC4899)
val Success = Color(0xFF10B981)

/** Degradê da marca: roxo → rosa. */
val BrandGradient = Brush.linearGradient(listOf(VioletDeep, Purple, Pink))
val BrandGradientHorizontal = Brush.horizontalGradient(listOf(Violet, Pink))

private val Light = lightColorScheme(
    primary = Violet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE4FF),
    onPrimaryContainer = Color(0xFF2E0A6B),
    secondary = Pink,
    onSecondary = Color.White,
    background = Color(0xFFF7F5FC),
    onBackground = Color(0xFF1C1A24),
    surface = Color.White,
    onSurface = Color(0xFF1C1A24),
    surfaceVariant = Color(0xFFF0ECF8),
    onSurfaceVariant = Color(0xFF66617A),
    outline = Color(0xFFD9D3E8),
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF9F1239),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFC4B5FD),
    onPrimary = Color(0xFF2E0A6B),
    primaryContainer = Color(0xFF3B1E78),
    onPrimaryContainer = Color(0xFFEDE4FF),
    secondary = Color(0xFFF9A8D4),
    onSecondary = Color(0xFF500724),
    background = Color(0xFF0F0D16),
    onBackground = Color(0xFFECE8F5),
    surface = Color(0xFF1A1724),
    onSurface = Color(0xFFECE8F5),
    surfaceVariant = Color(0xFF262236),
    onSurfaceVariant = Color(0xFFB3ACC8),
    outline = Color(0xFF3A3450),
    errorContainer = Color(0xFF4C0519),
    onErrorContainer = Color(0xFFFECDD3),
)

private val AppTypography = Typography().run {
    copy(
        displaySmall = displaySmall.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun InBaixadorTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = AppTypography,
        content = content,
    )
}

val SectionTitle = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 0.6.sp)
