package dev.toghrul.ember.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.toghrul.ember.R

/**
 * Palette follows the theme. Backed by state so canvas draws and composables update together.
 *
 * Chrome is a neutral ramp (near-black at night, warm paper by day). Colour lives in the widget glows: each [Hue] means
 * one thing everywhere (focus, reading, practice, streak, recall, planning), so a colour is never decoration.
 */
object EmberColors {
    internal var dark by mutableStateOf(true)
    private fun pick(night: Long, day: Long) = Color(if (dark) night else day)
    val Background get() = pick(0xFF050506, 0xFFF3F2EF)
    val Surface get() = pick(0xFF111113, 0xFFFFFFFF)
    val Raised get() = pick(0xFF1B1B1E, 0xFFE9E7E3)
    val Border get() = pick(0xFF26262A, 0xFFDCDAD5)
    val Text get() = pick(0xFFF4F4F5, 0xFF111113)
    val Secondary get() = pick(0xFFC4C4CA, 0xFF3D3D44)
    val Muted get() = pick(0xFF8E8E96, 0xFF64646C)
    // Accent text: the ember of the logo. Darker by day so small text keeps 4.5:1 on paper.
    val Orange get() = pick(0xFFFF8A3D, 0xFFB8480E)
    val Gold get() = pick(0xFFFFC98A, 0xFF8A4B0B)
    val Blue get() = pick(0xFF9DB8FF, 0xFF2448B8)
    val Green get() = pick(0xFF8EE0B6, 0xFF13693F)
    val Error get() = pick(0xFFFFB4AB, 0xFFB3261E)
    val Accents get() = listOf(Orange, pick(0xFFB9A8FF, 0xFF5B3FD0), pick(0xFF8FD3E8, 0xFF0F6F86), Green, Gold)
    fun accent(index: Int) = Accents.getOrElse(index) { Orange }
}

/** Widget glow colours. Each one is a meaning, not a style. */
enum class Hue(private val night: Long, private val day: Long) {
    Focus(0xFFFF5A14, 0xFFFF9A5C),
    Reading(0xFF6D4BFF, 0xFFB49CFF),
    Practice(0xFFE89A0C, 0xFFFFC96B),
    Streak(0xFF14A86C, 0xFF7ED9AE),
    Recall(0xFFD92E63, 0xFFFF9BB8),
    Plan(0xFF2D63F0, 0xFF93B4FF),
    Neutral(0xFF3A3A40, 0xFFD6D4CF);
    val color: Color get() = Color(if (EmberColors.dark) night else day)
}

@OptIn(ExperimentalTextApi::class)
private fun geist(weight: Int) = Font(R.font.geist, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))
@OptIn(ExperimentalTextApi::class)
private fun geistMono(weight: Int) = Font(R.font.geist_mono, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

val Geist = FontFamily(geist(400), geist(500), geist(600))
val GeistMono = FontFamily(geistMono(400), geistMono(500))

@Composable
fun EmberTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    // Set before any child reads the palette.
    if (EmberColors.dark != darkTheme) EmberColors.dark = darkTheme
    val base = if (darkTheme) darkColorScheme() else lightColorScheme()
    // On dark the primary action is an off-white pill with dark text; the ember accent stays for the one figure that matters.
    val container = if (darkTheme) Color(0xFF2A1A10) else Color(0xFFFFE6D3)
    MaterialTheme(
        colorScheme = base.copy(
            primary = EmberColors.Text, onPrimary = EmberColors.Background,
            primaryContainer = container, onPrimaryContainer = EmberColors.Gold,
            secondary = EmberColors.Orange, onSecondary = EmberColors.Background,
            secondaryContainer = EmberColors.Raised, onSecondaryContainer = EmberColors.Text,
            tertiaryContainer = EmberColors.Raised, onTertiaryContainer = EmberColors.Text,
            background = EmberColors.Background, onBackground = EmberColors.Text,
            surface = EmberColors.Surface, onSurface = EmberColors.Text,
            surfaceVariant = EmberColors.Raised, onSurfaceVariant = EmberColors.Muted,
            outline = EmberColors.Border, outlineVariant = EmberColors.Border, error = EmberColors.Error,
            surfaceContainerLowest = EmberColors.Background,
            surfaceContainerLow = EmberColors.Surface,
            surfaceContainer = EmberColors.Surface,
            surfaceContainerHigh = EmberColors.Raised,
            surfaceContainerHighest = EmberColors.Raised,
        ),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(28.dp),
        ),
        typography = Typography(
            displayLarge = TextStyle(fontFamily = Geist, fontSize = 56.sp, lineHeight = 60.sp, fontWeight = FontWeight.Medium, letterSpacing = (-1.5).sp),
            displayMedium = TextStyle(fontFamily = Geist, fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.Medium, letterSpacing = (-1).sp),
            displaySmall = TextStyle(fontFamily = Geist, fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.8).sp),
            headlineLarge = TextStyle(fontFamily = Geist, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.6).sp),
            headlineMedium = TextStyle(fontFamily = Geist, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.4).sp),
            headlineSmall = TextStyle(fontFamily = Geist, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium),
            titleLarge = TextStyle(fontFamily = Geist, fontSize = 19.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium),
            titleMedium = TextStyle(fontFamily = Geist, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
            titleSmall = TextStyle(fontFamily = Geist, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
            bodyLarge = TextStyle(fontFamily = Geist, fontSize = 16.sp, lineHeight = 24.sp),
            bodyMedium = TextStyle(fontFamily = Geist, fontSize = 14.sp, lineHeight = 21.sp),
            bodySmall = TextStyle(fontFamily = Geist, fontSize = 12.sp, lineHeight = 18.sp),
            labelLarge = TextStyle(fontFamily = Geist, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
            labelMedium = TextStyle(fontFamily = Geist, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
            labelSmall = TextStyle(fontFamily = GeistMono, fontSize = 11.sp, lineHeight = 16.sp),
        ),
    ) {
        // Text outside a Surface would otherwise default to black, which vanishes on the dark base.
        CompositionLocalProvider(LocalContentColor provides EmberColors.Text, content = content)
    }
}
