package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = MeadowTealLight,
    onPrimary = TwilightBg,
    primaryContainer = MeadowTealDark,
    onPrimaryContainer = Color(0xFFC2F2EB),
    secondary = TerracottaCoral,
    onSecondary = TwilightBg,
    secondaryContainer = Color(0xFF5A2A1F),
    onSecondaryContainer = TerracottaSoft,
    tertiary = SunlitAmber,
    onTertiary = TwilightBg,
    tertiaryContainer = Color(0xFF543C10),
    onTertiaryContainer = SunlitAmberSoft,
    background = TwilightBg,
    onBackground = TwilightCream,
    surface = TwilightSurface,
    onSurface = TwilightCream,
    surfaceVariant = TwilightSurfaceVariant,
    onSurfaceVariant = TwilightMuted,
    outline = Color(0xFF425960)
)

private val LightColorScheme = lightColorScheme(
    primary = MeadowTeal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2F3EE),
    onPrimaryContainer = Color(0xFF0E3C37),
    secondary = TerracottaCoral,
    onSecondary = Color.White,
    secondaryContainer = TerracottaSoft,
    onSecondaryContainer = Color(0xFF5C2216),
    tertiary = SunlitAmber,
    onTertiary = InkDark,
    tertiaryContainer = SunlitAmberSoft,
    onTertiaryContainer = Color(0xFF4B3405),
    background = WarmCream,
    onBackground = InkDark,
    surface = WarmSurface,
    onSurface = InkDark,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = InkMuted,
    outline = Color(0xFFC8C2B4)
)

val TownshipShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun ModernTownshipTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = TownshipTypography,
        shapes = TownshipShapes,
        content = content
    )
}
