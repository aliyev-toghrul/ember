package dev.toghrul.ember.ui

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object EmberColors {
    val Background = Color(0xFF080D18)
    val Surface = Color(0xFF101B2E)
    val Raised = Color(0xFF1B2A42)
    val Border = Color(0xFF35465F)
    val Text = Color(0xFFF1F4FA)
    val Muted = Color(0xFFACB9CD)
    val Orange = Color(0xFFFF7A38)
    val Gold = Color(0xFFFFD29A)
    val Blue = Color(0xFFA8C7FA)
    val Green = Color(0xFFAACFB1)
    val Error = Color(0xFFFFB4AB)
    val Accents = listOf(Orange, Color(0xFFB8B1EC), Color(0xFF9EC6DB), Green, Gold)
    fun accent(index: Int) = Accents.getOrElse(index) { Orange }
}

@Composable
fun EmberTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = EmberColors.Orange, onPrimary = EmberColors.Background,
            primaryContainer = Color(0xFF382A26), onPrimaryContainer = EmberColors.Gold,
            secondary = EmberColors.Gold, onSecondary = EmberColors.Background,
            secondaryContainer = Color(0xFF382A26), onSecondaryContainer = EmberColors.Gold,
            tertiaryContainer = EmberColors.Raised, onTertiaryContainer = EmberColors.Text,
            background = EmberColors.Background, onBackground = EmberColors.Text,
            surface = EmberColors.Surface, onSurface = EmberColors.Text,
            surfaceVariant = EmberColors.Raised, onSurfaceVariant = EmberColors.Muted,
            outline = EmberColors.Border, error = EmberColors.Error,
            surfaceContainerLowest = EmberColors.Background,
            surfaceContainerLow = EmberColors.Surface,
            surfaceContainer = EmberColors.Surface,
            surfaceContainerHigh = EmberColors.Raised,
            surfaceContainerHighest = Color(0xFF283B56),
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
