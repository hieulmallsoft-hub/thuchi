package com.sothuchi.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sothuchi.app.R
import com.sothuchi.app.data.ThemePref
import com.sothuchi.app.data.TxnType

/*
 * Warm and cute: cream paper, cocoa text, coral buttons and soft pink cards, with a cat keeping company.
 * Green is money coming in, a brick red is a warning or spending chart.
 */
val Ink = Color(0xFF4E2E27)
val Green = Color(0xFF2E8A58)
val Red = Color(0xFFC8493F)
val Violet = Color(0xFF9A78B8) // money moved between wallets
val Amber = Color(0xFFCF8A2E)
val Coral = Color(0xFFE66F5E)

/** A user-chosen category colour, toned down so charts and bars sit quietly on the page. */
fun calm(c: Long): Color = lerp(Color(c), Color(0xFF8B8D93), 0.35f)

fun typeColor(t: TxnType): Color = when (t) {
    TxnType.EXPENSE -> Red
    TxnType.INCOME -> Green
    TxnType.TRANSFER -> Violet
}

/** True in dark mode: a few hand-drawn things (shadows, hairlines) need to know. */
val LocalDark = staticCompositionLocalOf { false }

private val Light = lightColorScheme(
    primary = Coral, onPrimary = Color.White, primaryContainer = Color(0xFFFDE3DC), onPrimaryContainer = Ink,
    secondary = Coral, secondaryContainer = Color(0xFFFDE3DC), onSecondaryContainer = Ink,
    tertiary = Green, onTertiary = Color.White,
    background = Color(0xFFFFF5EE), onBackground = Ink, surface = Color(0xFFFFFCFA), onSurface = Ink,
    surfaceVariant = Color(0xFFFBECE4), onSurfaceVariant = Color(0xFF8F6E65),
    surfaceContainer = Color(0xFFFFFCFA), surfaceContainerHigh = Color(0xFFFFFCFA), surfaceContainerHighest = Color(0xFFFBE4DA),
    surfaceContainerLow = Color(0xFFFFFCFA), surfaceContainerLowest = Color.White,
    outline = Color(0xFFD9BFB4), outlineVariant = Color(0xFFF5E2D9), error = Color(0xFFC53D33),
)

private val Cocoa = Color(0xFFF8E9E2)

private val Dark = darkColorScheme(
    primary = Color(0xFFF59A8C), onPrimary = Color(0xFF3A1A14), primaryContainer = Color(0xFF4A302A), onPrimaryContainer = Cocoa,
    secondary = Color(0xFFF59A8C), secondaryContainer = Color(0xFF4A302A), onSecondaryContainer = Cocoa,
    tertiary = Color(0xFF6FD09E), onTertiary = Color(0xFF12301F),
    background = Color(0xFF1B1311), onBackground = Cocoa, surface = Color(0xFF281D1A), onSurface = Cocoa,
    surfaceVariant = Color(0xFF362824), onSurfaceVariant = Color(0xFFBE9F95),
    surfaceContainer = Color(0xFF281D1A), surfaceContainerHigh = Color(0xFF30231F), surfaceContainerHighest = Color(0xFF45332E),
    surfaceContainerLow = Color(0xFF281D1A), surfaceContainerLowest = Color(0xFF171010),
    outline = Color(0xFF6B524B), outlineVariant = Color(0xFF3C2D29), error = Color(0xFFFF8A7A),
)

/** Nunito (SIL Open Font License, see assets/nunito_license.txt): rounded, with full Vietnamese. */
@OptIn(ExperimentalTextApi::class)
val Rounded = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold).map {
        Font(R.font.nunito, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    },
)

private val Type = Typography().let { t ->
    // Keep letter spacing in sp: text field labels animate between two styles, and mixing em with sp crashes.
    fun TextStyle.tight(ls: Double = -0.01) = copy(letterSpacing = (fontSize.value * ls).sp, fontFamily = Rounded)
    t.copy(
        displaySmall = t.displaySmall.copy(fontWeight = FontWeight.Bold).tight(-0.035),
        headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.Bold).tight(-0.03),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold).tight(-0.03),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 26.sp).tight(-0.025),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold).tight(),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 17.sp).tight(-0.01),
        titleSmall = t.titleSmall.copy(fontWeight = FontWeight.SemiBold).tight(-0.005),
        bodyLarge = t.bodyLarge.tight(-0.005),
        bodyMedium = t.bodyMedium.tight(0.0),
        bodySmall = t.bodySmall.tight(0.0),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold).tight(0.0),
        labelMedium = t.labelMedium.copy(fontWeight = FontWeight.SemiBold).tight(0.0),
        labelSmall = t.labelSmall.tight(0.02),
    )
}

/** The big balance number on the overview. */
val MoneyDisplay = TextStyle(fontFamily = Rounded, fontSize = 42.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp, lineHeight = 52.sp)

@Composable
/** The plain colour of the page in light or dark, for laying over a wallpaper. */
fun pageColor(dark: Boolean): Color = if (dark) Dark.background else Light.background

/** With a [wallpaper] the page colour turns clear, so the picture behind the screens shows through (cards keep their own colours). */
@Composable
fun AppTheme(pref: ThemePref, wallpaper: Boolean = false, content: @Composable () -> Unit) {
    val dark = when (pref) {
        ThemePref.SYSTEM -> isSystemInDarkTheme()
        ThemePref.LIGHT -> false
        ThemePref.DARK -> true
    }
    CompositionLocalProvider(LocalDark provides dark) {
        MaterialTheme(
            colorScheme = (if (dark) Dark else Light).let { if (wallpaper) it.copy(background = Color.Transparent) else it },
            typography = Type,
            shapes = Shapes(
                extraSmall = RoundedCornerShape(10.dp), small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(20.dp),
                large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(28.dp),
            ),
            content = content,
        )
    }
}
