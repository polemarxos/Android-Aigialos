package com.polemarxos.aigialos.ui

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
import com.polemarxos.aigialos.data.ThemeMode

private val Light = lightColorScheme(
    primary = Color(0xFF0B5FC0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5E6FF),
    onPrimaryContainer = Color(0xFF001B3E),
    secondary = Color(0xFF00839B),
    secondaryContainer = Color(0xFFC6F1FA),
    onSecondaryContainer = Color(0xFF00262E),
    tertiary = Color(0xFFB86E00),
    tertiaryContainer = Color(0xFFFFE3BC),
    onTertiaryContainer = Color(0xFF2C1700),
    background = Color(0xFFF6FAFF),
    surface = Color(0xFFF6FAFF),
    surfaceContainer = Color(0xFFE9F0F9),
    surfaceContainerHigh = Color(0xFFE2EAF4),
    surfaceContainerLow = Color(0xFFF0F5FC),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF9FC8FF),
    onPrimary = Color(0xFF003064),
    primaryContainer = Color(0xFF0B4A94),
    onPrimaryContainer = Color(0xFFD5E6FF),
    secondary = Color(0xFF7AD6EA),
    secondaryContainer = Color(0xFF004E5C),
    onSecondaryContainer = Color(0xFFC6F1FA),
    tertiary = Color(0xFFFFB960),
    tertiaryContainer = Color(0xFF5C3700),
    onTertiaryContainer = Color(0xFFFFE3BC),
    background = Color(0xFF0F141B),
    surface = Color(0xFF0F141B),
    surfaceContainer = Color(0xFF1B2129),
    surfaceContainerHigh = Color(0xFF252B34),
    surfaceContainerLow = Color(0xFF161B22),
)

@Composable
fun AigialosTheme(mode: ThemeMode, dynamic: Boolean, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val scheme = when {
        dynamic && Build.VERSION.SDK_INT >= 31 ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
