package com.bdzilnik.crm.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Палітра, перенесена з CSS веб-версії Bdzilnik (index.html).
 * Світла — один в один із вебом; темна — адаптація під вимогу ТЗ
 * «темна тема із зеленим акцентним кольором #4CAF50».
 */
@Immutable
data class CrmPalette(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val secondaryBtn: Color,
    val border: Color,
    val cardBorder: Color,
    val text: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val header: Color,
    val onHeader: Color,
    val green: Color,
    val greenSoft: Color,
    val greenText: Color,
    val orangeSoft: Color,
    val orangeText: Color,
    val redSoft: Color,
    val redText: Color,
    val redBorder: Color,
    val greySoft: Color,
    val greyText: Color,
    val blueSoft: Color,
    val blueText: Color,
    val yellowSoft: Color,
    val yellowText: Color,
    val amber: Color,
    val urgentBorder: Color,
)

val Green = Color(0xFF4CAF50)

val LightPalette = CrmPalette(
    isDark = false,
    bg = Color(0xFFF4F4F9),
    surface = Color.White,
    surfaceAlt = Color(0xFFFAFAFA),
    secondaryBtn = Color(0xFFEEEEEE),
    border = Color(0xFFDDDDDD),
    cardBorder = Color(0xFFC4C0C0),
    text = Color(0xFF333333),
    textSecondary = Color(0xFF666666),
    textMuted = Color(0xFF888888),
    header = Green,
    onHeader = Color.White,
    green = Green,
    greenSoft = Color(0xFFE8F5E9),
    greenText = Color(0xFF2E7D32),
    orangeSoft = Color(0xFFFFF3E0),
    orangeText = Color(0xFFE65100),
    redSoft = Color(0xFFFFEBEE),
    redText = Color(0xFFD32F2F),
    redBorder = Color(0xFFEF9A9A),
    greySoft = Color(0xFFF5F5F5),
    greyText = Color(0xFF757575),
    blueSoft = Color(0xFFE3F2FD),
    blueText = Color(0xFF1976D2),
    yellowSoft = Color(0xFFFFFDE7),
    yellowText = Color(0xFFF9A825),
    amber = Color(0xFFFFB300),
    urgentBorder = Color(0xFFFFE0B2),
)

val DarkPalette = CrmPalette(
    isDark = true,
    bg = Color(0xFF121212),
    surface = Color(0xFF1E1E1E),
    surfaceAlt = Color(0xFF252525),
    secondaryBtn = Color(0xFF2C2C2C),
    border = Color(0xFF3A3A3A),
    cardBorder = Color(0xFF353535),
    text = Color(0xFFE8E8E8),
    textSecondary = Color(0xFFB0B0B0),
    textMuted = Color(0xFF8A8A8A),
    header = Color(0xFF2E7D32),
    onHeader = Color.White,
    green = Green,
    greenSoft = Color(0x2E4CAF50),
    greenText = Color(0xFF81C784),
    orangeSoft = Color(0x2EFF9800),
    orangeText = Color(0xFFFFB74D),
    redSoft = Color(0x2EF44336),
    redText = Color(0xFFEF9A9A),
    redBorder = Color(0xFF8E3B3B),
    greySoft = Color(0xFF2A2A2A),
    greyText = Color(0xFF9E9E9E),
    blueSoft = Color(0x2E2196F3),
    blueText = Color(0xFF64B5F6),
    yellowSoft = Color(0x2EFFEB3B),
    yellowText = Color(0xFFFDD835),
    amber = Color(0xFFFFB300),
    urgentBorder = Color(0xFF7A5200),
)

val LocalCrm = staticCompositionLocalOf { DarkPalette }

object Crm {
    val c: CrmPalette
        @Composable get() = LocalCrm.current
}

@Composable
fun BdzilnikTheme(dark: Boolean, content: @Composable () -> Unit) {
    val p = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) darkColorScheme(
        primary = p.green, onPrimary = Color.White,
        background = p.bg, onBackground = p.text,
        surface = p.surface, onSurface = p.text, onSurfaceVariant = p.textSecondary,
        surfaceContainer = p.surface, surfaceContainerHigh = p.surface, surfaceContainerHighest = p.surfaceAlt,
        outline = p.border, error = p.redText,
    ) else lightColorScheme(
        primary = p.green, onPrimary = Color.White,
        background = p.bg, onBackground = p.text,
        surface = p.surface, onSurface = p.text, onSurfaceVariant = p.textSecondary,
        surfaceContainer = p.surface, surfaceContainerHigh = p.surface, surfaceContainerHighest = p.surfaceAlt,
        outline = p.border, error = p.redText,
    )
    CompositionLocalProvider(LocalCrm provides p) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
