package com.f7manager.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val PitchGreen = Color(0xFF2E8B47)
val PitchGreenDark = Color(0xFF277A3D)
val GoalkeeperColor = Color(0xFFF2A900)
val WinColor = Color(0xFF2E7D32)
val DrawColor = Color(0xFF8D6E00)
val LossColor = Color(0xFFC62828)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1B7F3B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFA6F4B5),
    onPrimaryContainer = Color(0xFF00210B),
    secondary = Color(0xFF4F6353),
    secondaryContainer = Color(0xFFD2E8D4),
    tertiary = Color(0xFF3A646F),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8BD89B),
    onPrimary = Color(0xFF003916),
    primaryContainer = Color(0xFF005323),
    onPrimaryContainer = Color(0xFFA6F4B5),
    secondary = Color(0xFFB6CCB8),
    secondaryContainer = Color(0xFF384B3C),
    tertiary = Color(0xFFA2CEDA),
)

@Composable
fun F7Theme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
