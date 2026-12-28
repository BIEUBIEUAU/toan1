package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val KidsLightColorScheme = lightColorScheme(
    primary = SkyPrimary,
    onPrimary = CardWhite,
    primaryContainer = SkyContainer,
    onPrimaryContainer = SkyPrimaryDark,
    secondary = CoralAccent,
    onSecondary = CardWhite,
    secondaryContainer = CoralSoft,
    onSecondaryContainer = InkDark,
    tertiary = MintSuccess,
    onTertiary = CardWhite,
    tertiaryContainer = MintSoft,
    onTertiaryContainer = MintDark,
    background = CreamBackground,
    onBackground = InkDark,
    surface = CardWhite,
    onSurface = InkDark,
    surfaceVariant = CardCream,
    onSurfaceVariant = InkMedium,
    outline = BorderSoft,
    error = ErrorRed,
    errorContainer = ErrorSoft,
    onErrorContainer = ErrorRed,
)

private val KidsDarkColorScheme = darkColorScheme(
    primary = Color(0xFF64B5F6),
    onPrimary = Color(0xFF0A223A),
    primaryContainer = Color(0xFF1A3A5A),
    onPrimaryContainer = Color(0xFFD6EAFF),
    secondary = Color(0xFFFF8A65),
    onSecondary = Color(0xFF33150A),
    secondaryContainer = Color(0xFF4B271B),
    onSecondaryContainer = Color(0xFFFFDFD3),
    tertiary = Color(0xFF4AD996),
    onTertiary = Color(0xFF062E1B),
    tertiaryContainer = Color(0xFF174530),
    onTertiaryContainer = Color(0xFFC9FBE2),
    background = Color(0xFF101926),
    onBackground = Color(0xFFF0F4FA),
    surface = Color(0xFF182436),
    onSurface = Color(0xFFF0F4FA),
    surfaceVariant = Color(0xFF213047),
    onSurfaceVariant = Color(0xFFB5C3D6),
    outline = Color(0xFF324663),
    error = Color(0xFFFF6B6B),
    errorContainer = Color(0xFF4A1F23),
    onErrorContainer = Color(0xFFFFD8DB),
)

private val KidsShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

val LocalIsDarkTheme = staticCompositionLocalOf { false }

@Composable
fun Toan1SieuThiTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val scheme = if (darkTheme) KidsDarkColorScheme else KidsLightColorScheme
    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AppTypography,
            shapes = KidsShapes,
            content = content,
        )
    }
}
