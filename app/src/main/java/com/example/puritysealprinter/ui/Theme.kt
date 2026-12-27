package com.example.puritysealprinter.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.puritysealprinter.format.Renderer

object Imperial {
    val Black = Color(0xFF0E0C0B)
    val Charcoal = Color(0xFF191613)
    val Iron = Color(0xFF26221E)
    val Edge = Color(0xFF4A4034)
    val Gold = Color(0xFFC9A24B)
    val Parchment = Color(0xFFE8D9AE)
    val Ivory = Color(0xFFEFE7D3)
    val Faded = Color(0xFFA2977F)
    val Wax = Color(0xFF8E1616)
    val Alarm = Color(0xFFD32F2F)
    val Paper = Color(0xFFF6F2E8)
    val Ink = Color(0xFF221C14)
    val Verdant = Color(0xFF7FA35C)
}

/** The bundled seal face, which also holds the emblems. */
val SealFont: FontFamily by lazy { FontFamily(Renderer.calibanFace) }

private val colours = darkColorScheme(
    primary = Imperial.Gold,
    onPrimary = Color(0xFF1B1405),
    primaryContainer = Color(0xFF4A3A14),
    onPrimaryContainer = Imperial.Parchment,
    secondary = Imperial.Parchment,
    onSecondary = Imperial.Ink,
    secondaryContainer = Color(0xFF4A3A14),
    onSecondaryContainer = Imperial.Parchment,
    tertiary = Imperial.Wax,
    onTertiary = Imperial.Ivory,
    background = Imperial.Black,
    onBackground = Imperial.Ivory,
    surface = Imperial.Charcoal,
    onSurface = Imperial.Ivory,
    surfaceVariant = Imperial.Iron,
    onSurfaceVariant = Imperial.Faded,
    surfaceContainer = Imperial.Charcoal,
    surfaceContainerLow = Imperial.Charcoal,
    surfaceContainerHigh = Imperial.Iron,
    surfaceContainerHighest = Imperial.Iron,
    outline = Imperial.Edge,
    outlineVariant = Color(0xFF332D26),
    error = Imperial.Alarm,
    onError = Color.White,
)

@Composable
fun ImperialTheme(content: @Composable () -> Unit) {
    val base = Typography()
    val serif = FontFamily.Serif
    MaterialTheme(
        colorScheme = colours,
        typography = base.copy(
            titleLarge = base.titleLarge.copy(fontFamily = SealFont, letterSpacing = 1.sp),
            titleMedium = base.titleMedium.copy(fontFamily = serif, fontWeight = FontWeight.Bold),
            titleSmall = base.titleSmall.copy(fontFamily = serif, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp),
            labelLarge = base.labelLarge.copy(letterSpacing = 0.8.sp),
        ),
        content = content,
    )
}
