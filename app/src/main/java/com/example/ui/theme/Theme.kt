package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryBlueLight,
    onPrimary = SafeNavy900,
    primaryContainer = PrimaryBlueDark,
    onPrimaryContainer = Color.White,
    secondary = AccentEmeraldLight,
    onSecondary = SafeNavy900,
    secondaryContainer = AccentEmeraldDark,
    onSecondaryContainer = Color.White,
    tertiary = WarningAmber,
    error = DangerRed,
    background = SafeNavy900,
    surface = SafeNavy800,
    surfaceVariant = SafeSlate700,
    onBackground = Color.White,
    onSurface = Color.White,
    onSurfaceVariant = SafeSlate200
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = PrimaryBlueDark,
    secondary = AccentEmerald,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCFCE7),
    onSecondaryContainer = AccentEmeraldDark,
    tertiary = WarningOrange,
    error = DangerCrimson,
    background = Color(0xFFF8FAFC),
    surface = Color.White,
    surfaceVariant = SafeSlate100,
    onBackground = SafeNavy900,
    onSurface = SafeNavy900,
    onSurfaceVariant = SafeSlate600
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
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
        typography = Typography,
        content = content
    )
}

