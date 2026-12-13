package com.github.daibiaochen6blip.dayform.core.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF2E6B5E),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF4C6359),
    background = Color(0xFFF6FAF7),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE3EAE5),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FD6C4),
    onPrimary = Color(0xFF00382E),
    secondary = Color(0xFFB3CCC1),
    background = Color(0xFF0F1412),
    surface = Color(0xFF171D1A),
    surfaceVariant = Color(0xFF3F4945),
)

/**
 * 全应用唯一的主题。插件页面只从 MaterialTheme 取色，因此主题切换自动同步。
 */
@Composable
fun DayformTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
