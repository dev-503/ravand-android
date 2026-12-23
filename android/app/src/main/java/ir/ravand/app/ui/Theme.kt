package ir.ravand.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import ir.ravand.app.R

/**
 * سیستم تم سه‌لایه رَوَند (بر اساس معماری توکن‌های Kashi Theming):
 * 1. پالت‌های پایه (Accent Palettes) با رنگ‌های نرم‌تر برای حالت تاریک
 * 2. توکن‌های معنایی (Semantic Tokens) مستقل برای Light / Dark
 * 3. نگاشت مستقیم به MaterialTheme + LocalRavandTokens
 */
data class Accent(
    val primary: Int,
    val primaryDarkMode: Int,
    val dark: Int,
    val light: Int,
    val darkContainer: Int,
    val onPrimary: Int = 0xFFFFFFFF.toInt(),
)

data class RavandSemanticTokens(
    val isDark: Boolean,
    val successBg: Color,
    val successFg: Color,
    val warningBg: Color,
    val warningFg: Color,
    val dangerBg: Color,
    val dangerFg: Color,
    val infoBg: Color,
    val infoFg: Color,
    val borderSubtle: Color,
)

private val LightSemanticTokens = RavandSemanticTokens(
    isDark = false,
    successBg = Color(0xFFE8F7F1),
    successFg = Color(0xFF147D58),
    warningBg = Color(0xFFFFF4E5),
    warningFg = Color(0xFF9A5608),
    dangerBg = Color(0xFFFDECEC),
    dangerFg = Color(0xFFB3261E),
    infoBg = Color(0xFFECF1FF),
    infoFg = Color(0xFF284B9E),
    borderSubtle = Color(0xFFE2E8E6),
)

private val DarkSemanticTokens = RavandSemanticTokens(
    isDark = true,
    successBg = Color(0xFF132E25),
    successFg = Color(0xFF6EE7B7),
    warningBg = Color(0xFF332511),
    warningFg = Color(0xFFFCD34D),
    dangerBg = Color(0xFF36181A),
    dangerFg = Color(0xFFFCA5A5),
    infoBg = Color(0xFF172540),
    infoFg = Color(0xFF93C5FD),
    borderSubtle = Color(0xFF2D3A36),
)

val LocalRavandTokens = staticCompositionLocalOf { LightSemanticTokens }

fun accentFor(id: String): Accent = when (id) {
    "dark" -> Accent(
        primary = 0xFFD96B27.toInt(),
        primaryDarkMode = 0xFFF3A469.toInt(),
        dark = 0xFFA34B12.toInt(),
        light = 0xFFFFF2E9.toInt(),
        darkContainer = 0xFF3B2415.toInt(),
    )
    "blue" -> Accent(
        primary = 0xFF3B66D9.toInt(),
        primaryDarkMode = 0xFF8AA8F8.toInt(),
        dark = 0xFF284B9E.toInt(),
        light = 0xFFECF1FF.toInt(),
        darkContainer = 0xFF1B2B4F.toInt(),
    )
    "brown" -> Accent(
        primary = 0xFF8B6A49.toInt(),
        primaryDarkMode = 0xFFD2B290.toInt(),
        dark = 0xFF63482E.toInt(),
        light = 0xFFF6EFE9.toInt(),
        darkContainer = 0xFF33271D.toInt(),
    )
    "mono" -> Accent(
        primary = 0xFF3A4240.toInt(),
        primaryDarkMode = 0xFFB8C4C1.toInt(),
        dark = 0xFF212625.toInt(),
        light = 0xFFEFF2F1.toInt(),
        darkContainer = 0xFF2A3331.toInt(),
    )
    else -> Accent(
        primary = 0xFF1C966C.toInt(),
        primaryDarkMode = 0xFF5AD6A7.toInt(),
        dark = 0xFF0E6E4D.toInt(),
        light = 0xFFE8F7F1.toInt(),
        darkContainer = 0xFF123328.toInt(),
    )
}

private fun Typography.withFont(family: FontFamily): Typography {
    fun TextStyle.styled(bold: Boolean): TextStyle = copy(
        fontFamily = family,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium,
    )

    return copy(
        displayLarge = displayLarge.styled(true),
        displayMedium = displayMedium.styled(true),
        displaySmall = displaySmall.styled(true),
        headlineLarge = headlineLarge.styled(true),
        headlineMedium = headlineMedium.styled(true),
        headlineSmall = headlineSmall.styled(true),
        titleLarge = titleLarge.styled(true),
        titleMedium = titleMedium.styled(true),
        titleSmall = titleSmall.styled(true),
        bodyLarge = bodyLarge.styled(false),
        bodyMedium = bodyMedium.styled(false),
        bodySmall = bodySmall.styled(false),
        labelLarge = labelLarge.styled(true),
        labelMedium = labelMedium.styled(false),
        labelSmall = labelSmall.styled(false),
    )
}

@Composable
fun RavandTheme(
    themeId: String,
    fontId: String,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val accent = accentFor(themeId)
    val tokens = if (darkTheme) DarkSemanticTokens else LightSemanticTokens

    val colors = if (darkTheme) {
        darkColorScheme(
            primary = Color(accent.primaryDarkMode),
            onPrimary = Color(0xFF0E1B16),
            primaryContainer = Color(accent.darkContainer),
            onPrimaryContainer = Color(accent.primaryDarkMode),
            secondary = Color(accent.primaryDarkMode),
            onSecondary = Color(0xFF0E1B16),
            secondaryContainer = Color(accent.darkContainer),
            onSecondaryContainer = Color(accent.primaryDarkMode),
            background = Color(0xFF0F1614),
            onBackground = Color(0xFFE8EFEC),
            surface = Color(0xFF17211E),
            onSurface = Color(0xFFE8EFEC),
            surfaceVariant = Color(0xFF212E2A),
            onSurfaceVariant = Color(0xFF9FB0AA),
            error = Color(0xFFFCA5A5),
            onError = Color(0xFF3F0D0D),
            outline = Color(0xFF2D3A36),
        )
    } else {
        lightColorScheme(
            primary = Color(accent.primary),
            onPrimary = Color(accent.onPrimary),
            primaryContainer = Color(accent.light),
            onPrimaryContainer = Color(accent.dark),
            secondary = Color(accent.dark),
            onSecondary = Color.White,
            secondaryContainer = Color(accent.light),
            onSecondaryContainer = Color(accent.dark),
            background = Color(0xFFF5F7F6),
            onBackground = Color(0xFF192421),
            surface = Color.White,
            onSurface = Color(0xFF192421),
            surfaceVariant = Color(0xFFF0F4F2),
            onSurfaceVariant = Color(0xFF53635E),
            error = Color(0xFFB3261E),
            onError = Color.White,
            outline = Color(0xFFD5DEDB),
        )
    }

    val fontFamily = if (fontId == "arad") {
        FontFamily(
            Font(R.font.arad),
            Font(R.font.arad_bold, weight = FontWeight.Bold),
        )
    } else {
        FontFamily.SansSerif
    }

    MaterialTheme(
        colorScheme = colors,
        typography = Typography().withFont(fontFamily),
    ) {
        CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Rtl,
            LocalRavandTokens provides tokens,
        ) {
            content()
        }
    }
}
