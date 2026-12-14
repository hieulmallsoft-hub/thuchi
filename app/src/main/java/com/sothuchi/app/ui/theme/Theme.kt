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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sothuchi.app.data.ThemePref
import com.sothuchi.app.data.TxnType

/*
 * Quiet, editorial look: warm off-white paper, near-black ink for text and buttons, flat cards with a hairline edge.
 * Colour is kept for meaning only: green is money coming in, a muted red is a warning or spending chart.
 */
val Ink = Color(0xFF17181C)
val Green = Color(0xFF15875F)
val Red = Color(0xFFC25341)
val Violet = Color(0xFF64748B) // money moved between wallets
val Amber = Color(0xFFB7791F)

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
    primary = Ink, onPrimary = Color.White, primaryContainer = Color(0xFFEDECE8), onPrimaryContainer = Ink,
    secondary = Ink, secondaryContainer = Color(0xFFEDECE8), onSecondaryContainer = Ink,
    tertiary = Green, onTertiary = Color.White,
    background = Color(0xFFF7F7F4), onBackground = Ink, surface = Color.White, onSurface = Ink,
    surfaceVariant = Color(0xFFF0EFEB), onSurfaceVariant = Color(0xFF75767D),
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFEDECE8),
    surfaceContainerLow = Color.White, surfaceContainerLowest = Color.White,
    outline = Color(0xFFC9C8C3), outlineVariant = Color(0xFFE8E7E2), error = Color(0xFFC0392B),
)

private val PaperDark = Color(0xFFF1F1EE)

private val Dark = darkColorScheme(
    primary = PaperDark, onPrimary = Ink, primaryContainer = Color(0xFF2A2C31), onPrimaryContainer = PaperDark,
    secondary = PaperDark, secondaryContainer = Color(0xFF2A2C31), onSecondaryContainer = PaperDark,
    tertiary = Color(0xFF4CC79B), onTertiary = Ink,
    background = Color(0xFF0E0F11), onBackground = PaperDark, surface = Color(0xFF17181B), onSurface = PaperDark,
    surfaceVariant = Color(0xFF222428), onSurfaceVariant = Color(0xFF94969D),
    surfaceContainer = Color(0xFF17181B), surfaceContainerHigh = Color(0xFF1D1F23), surfaceContainerHighest = Color(0xFF2A2C31),
    surfaceContainerLow = Color(0xFF17181B), surfaceContainerLowest = Color(0xFF121316),
    outline = Color(0xFF44474E), outlineVariant = Color(0xFF27292E), error = Color(0xFFF07C6C),
)

private val Type = Typography().let { t ->
    // Keep letter spacing in sp: text field labels animate between two styles, and mixing em with sp crashes.
    fun TextStyle.tight(ls: Double = -0.02) = copy(letterSpacing = (fontSize.value * ls).sp)
    t.copy(
        displaySmall = t.displaySmall.copy(fontWeight = FontWeight.Bold).tight(-0.035),
        headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.Bold).tight(-0.03),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold).tight(-0.03),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 26.sp).tight(-0.025),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold).tight(),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 17.sp).tight(-0.01),
        titleSmall = t.titleSmall.copy(fontWeight = FontWeight.Medium).tight(-0.005),
        bodyLarge = t.bodyLarge.tight(-0.005),
        bodyMedium = t.bodyMedium.tight(0.0),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.Medium).tight(0.0),
        labelSmall = t.labelSmall.tight(0.02),
    )
}

/** The big balance number on the overview. */
val MoneyDisplay = TextStyle(fontSize = 44.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-2).sp, lineHeight = 52.sp)

@Composable
fun AppTheme(pref: ThemePref, content: @Composable () -> Unit) {
    val dark = when (pref) {
        ThemePref.SYSTEM -> isSystemInDarkTheme()
        ThemePref.LIGHT -> false
        ThemePref.DARK -> true
    }
    CompositionLocalProvider(LocalDark provides dark) {
        MaterialTheme(
            colorScheme = if (dark) Dark else Light,
            typography = Type,
            shapes = Shapes(
                extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp),
                large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(28.dp),
            ),
            content = content,
        )
    }
}
