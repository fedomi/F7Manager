package com.f7manager.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.f7manager.data.DEFAULT_PLAYER_TEXT_COLOR
import com.f7manager.data.DEFAULT_PRIMARY_COLOR
import kotlin.math.max
import kotlin.math.min

val PitchGreen = Color(0xFF2E8B47)
val PitchGreenDark = Color(0xFF277A3D)
val GoalkeeperColor = Color(0xFFF2A900)
val WinColor = Color(0xFF2E7D32)
val DrawColor = Color(0xFF8D6E00)
val LossColor = Color(0xFFC62828)

/** Colores elegidos por el usuario para su equipo. */
@Immutable
data class TeamColors(val primary: Color, val playerText: Color)

val LocalTeamColors = staticCompositionLocalOf {
    TeamColors(Color(DEFAULT_PRIMARY_COLOR), Color(DEFAULT_PLAYER_TEXT_COLOR))
}

/** Relación de contraste WCAG entre dos colores (1 a 21). */
fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance() + 0.05f
    val lb = b.luminance() + 0.05f
    return max(la, lb) / min(la, lb)
}

/** Blanco o negro, el que mejor se lea sobre [background]. */
fun contentColorFor(background: Color): Color =
    if (contrastRatio(background, Color.White) >= contrastRatio(background, Color.Black)) Color.White else Color(0xFF111111)

private fun lightScheme(c: Color): ColorScheme {
    // Un primario casi blanco no se vería sobre el fondo claro: se oscurece un poco.
    val primary = if (c.luminance() > 0.8f) lerp(c, Color.Black, 0.45f) else c
    val primaryContainer = lerp(c, Color.White, 0.78f)
    val secondary = lerp(primary, Color(0xFF5F6368), 0.55f)
    val secondaryContainer = lerp(c, Color.White, 0.86f)
    return lightColorScheme(
        primary = primary,
        onPrimary = contentColorFor(primary),
        primaryContainer = primaryContainer,
        onPrimaryContainer = lerp(primary, Color.Black, 0.65f),
        secondary = secondary,
        onSecondary = contentColorFor(secondary),
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = lerp(primary, Color.Black, 0.7f),
        tertiary = lerp(primary, Color(0xFF3A646F), 0.5f),
    )
}

private fun darkScheme(c: Color): ColorScheme {
    // Un primario muy oscuro no se vería sobre el fondo oscuro: se aclara.
    val primary = if (c.luminance() < 0.12f) lerp(c, Color.White, 0.55f) else c
    val primaryContainer = lerp(c, Color.Black, 0.6f)
    val secondary = lerp(primary, Color(0xFFBDC1C6), 0.5f)
    val secondaryContainer = lerp(c, Color(0xFF1C1C1C), 0.72f)
    return darkColorScheme(
        primary = primary,
        onPrimary = contentColorFor(primary),
        primaryContainer = primaryContainer,
        onPrimaryContainer = lerp(primary, Color.White, 0.75f),
        secondary = secondary,
        onSecondary = contentColorFor(secondary),
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = lerp(primary, Color.White, 0.8f),
        tertiary = lerp(primary, Color(0xFFA2CEDA), 0.5f),
    )
}

@Composable
fun F7Theme(
    primaryColor: Int = DEFAULT_PRIMARY_COLOR,
    playerTextColor: Int = DEFAULT_PLAYER_TEXT_COLOR,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val primary = Color(primaryColor)
    val scheme = remember(primaryColor, darkTheme) { if (darkTheme) darkScheme(primary) else lightScheme(primary) }
    val teamColors = remember(primaryColor, playerTextColor) { TeamColors(primary, Color(playerTextColor)) }
    CompositionLocalProvider(LocalTeamColors provides teamColors) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
