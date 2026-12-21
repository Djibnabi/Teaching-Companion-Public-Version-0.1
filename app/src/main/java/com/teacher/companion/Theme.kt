package com.teacher.companion

import android.graphics.Typeface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---- Teaching Companion 2: brand palette (indigo + teal + sunny amber) ----
val Indigo = Color(0xFF3E55D6)
val Teal = Color(0xFF14B8A6)
val Amber = Color(0xFFFFB020)
val Coral = Color(0xFFFF6B6B)
val Grape = Color(0xFF8E5BE8)
val Sky = Color(0xFF38A8F5)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF3E55D6), onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E6FF), onPrimaryContainer = Color(0xFF16206B),
    secondary = Color(0xFF0E9F8F), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5F5EF), onSecondaryContainer = Color(0xFF053B35),
    tertiary = Color(0xFFE08A00), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEBC7), onTertiaryContainer = Color(0xFF4A2D00),
    background = Color(0xFFF6F7FD), onBackground = Color(0xFF1B1E33),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF1B1E33),
    surfaceVariant = Color(0xFFE9ECF8), onSurfaceVariant = Color(0xFF4A4F6B),
    outline = Color(0xFF8A90AE), outlineVariant = Color(0xFFD3D7EA),
    error = Color(0xFFD93B4A))

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF9DB0FF), onPrimary = Color(0xFF0E1A5C),
    primaryContainer = Color(0xFF2A3A9E), onPrimaryContainer = Color(0xFFE0E6FF),
    secondary = Color(0xFF5FE0CF), onSecondary = Color(0xFF00382F),
    secondaryContainer = Color(0xFF0B5E54), onSecondaryContainer = Color(0xFFD5F5EF),
    tertiary = Color(0xFFFFC857), onTertiary = Color(0xFF3F2700),
    tertiaryContainer = Color(0xFF5E3C00), onTertiaryContainer = Color(0xFFFFEBC7),
    background = Color(0xFF0F1226), onBackground = Color(0xFFE6E8F7),
    surface = Color(0xFF171B35), onSurface = Color(0xFFE6E8F7),
    surfaceVariant = Color(0xFF242949), onSurfaceVariant = Color(0xFFB9BEDC),
    outline = Color(0xFF7C82A6), outlineVariant = Color(0xFF353B63),
    error = Color(0xFFFF8A94))

/** Soft rounded system font (falls back to the normal one on devices that do not have it). */
private val Rounded: FontFamily = try { FontFamily(Typeface.create("sans-serif-rounded", Typeface.NORMAL)) } catch (e: Throwable) { FontFamily.SansSerif }

private fun ts(size: Int, w: FontWeight = FontWeight.Normal, line: Int = size + 6) =
    TextStyle(fontFamily = Rounded, fontSize = size.sp, fontWeight = w, lineHeight = line.sp)

private val AppType = Typography(
    displayLarge = ts(48, FontWeight.Bold, 56), displayMedium = ts(40, FontWeight.Bold, 48), displaySmall = ts(32, FontWeight.Bold, 40),
    headlineLarge = ts(30, FontWeight.Bold, 38), headlineMedium = ts(26, FontWeight.Bold, 34), headlineSmall = ts(22, FontWeight.Bold, 30),
    titleLarge = ts(21, FontWeight.Bold, 28), titleMedium = ts(17, FontWeight.SemiBold, 24), titleSmall = ts(15, FontWeight.SemiBold, 20),
    bodyLarge = ts(16, line = 24), bodyMedium = ts(15, line = 21), bodySmall = ts(13, line = 18),
    labelLarge = ts(15, FontWeight.SemiBold, 20), labelMedium = ts(13, FontWeight.Medium, 18), labelSmall = ts(12, FontWeight.Medium, 16))

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(32.dp))

@Composable
fun AppTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, typography = AppType, shapes = AppShapes, content = content)
}

fun appBarBrush(dark: Boolean) = Brush.horizontalGradient(
    if (dark) listOf(Color(0xFF1E2766), Color(0xFF0E6F66)) else listOf(Color(0xFF3E55D6), Color(0xFF14B8A6)))
