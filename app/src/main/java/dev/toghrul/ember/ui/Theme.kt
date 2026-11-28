package dev.toghrul.ember.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Palette follows the theme. Backed by state so canvas draws and composables update together. */
object EmberColors {
    internal var dark by mutableStateOf(true)
    private fun pick(night: Long, day: Long) = Color(if (dark) night else day)
    val Background get() = pick(0xFF09090B, 0xFFF7F7F8)
    val Surface get() = pick(0xFF121216, 0xFFFFFFFF)
    val Raised get() = pick(0xFF1E1E24, 0xFFF1F5F9)
    val Border get() = pick(0xFF2A2A31, 0xFFDDE1E8)
    val Text get() = pick(0xFFF8FAFC, 0xFF09090B)
    val Muted get() = pick(0xFF94A3B8, 0xFF556274)
    // Light accents are darker than the reference orange so small text keeps readable contrast.
    val Orange get() = pick(0xFFF97316, 0xFFC2410C)
    val Gold get() = pick(0xFFFFD29A, 0xFF92400E)
    val Blue get() = pick(0xFFA8C7FA, 0xFF1D4ED8)
    val Green get() = pick(0xFFAACFB1, 0xFF166534)
    val Error get() = pick(0xFFFFB4AB, 0xFFB3261E)
    val Accents get() = listOf(Orange, pick(0xFFB8B1EC, 0xFF4F46E5), pick(0xFF9EC6DB, 0xFF0F766E), Green, Gold)
    fun accent(index: Int) = Accents.getOrElse(index) { Orange }
}

@Composable
fun EmberTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    // Set before any child reads the palette.
    if (EmberColors.dark != darkTheme) EmberColors.dark = darkTheme
    val accentContainer = if (darkTheme) Color(0xFF3A2417) else Color(0xFFFFE4D1)
    val base = if (darkTheme) darkColorScheme() else lightColorScheme()
    MaterialTheme(
        colorScheme = base.copy(
            primary = EmberColors.Orange, onPrimary = EmberColors.Background,
            primaryContainer = accentContainer, onPrimaryContainer = EmberColors.Gold,
            secondary = EmberColors.Gold, onSecondary = EmberColors.Background,
            secondaryContainer = accentContainer, onSecondaryContainer = EmberColors.Gold,
            tertiaryContainer = EmberColors.Raised, onTertiaryContainer = EmberColors.Text,
            background = EmberColors.Background, onBackground = EmberColors.Text,
            surface = EmberColors.Surface, onSurface = EmberColors.Text,
            surfaceVariant = EmberColors.Raised, onSurfaceVariant = EmberColors.Muted,
            outline = EmberColors.Border, error = EmberColors.Error,
            surfaceContainerLowest = EmberColors.Background,
            surfaceContainerLow = EmberColors.Surface,
            surfaceContainer = EmberColors.Surface,
            surfaceContainerHigh = EmberColors.Raised,
            surfaceContainerHighest = EmberColors.Raised,
        ),
        typography = Typography(
            headlineLarge = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp),
            headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
            titleLarge = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.SemiBold),
            titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
            bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
            bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
            labelSmall = TextStyle(fontSize = 11.sp, fontFamily = FontFamily.Monospace),
        ), content = content,
    )
}
