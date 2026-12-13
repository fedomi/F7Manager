package com.f7manager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.f7manager.model.Formation
import com.f7manager.ui.theme.GoalkeeperColor
import com.f7manager.ui.theme.LocalTeamColors
import com.f7manager.ui.theme.contrastRatio
import com.f7manager.ui.theme.PitchGreen
import com.f7manager.ui.theme.PitchGreenDark

/** Lo mínimo que el campo necesita saber de un jugador para pintarlo. */
data class FieldPlayer(val name: String, val number: Int?)

private val CircleSize = 50.dp
private val SlotWidth = 84.dp

/**
 * Campo de fútbol 7 con los puestos de la [formation].
 * Si [onSlotClick] es null el campo es solo de lectura.
 */
@Composable
fun FootballField(
    formation: Formation,
    playerForSlot: (Int) -> FieldPlayer?,
    onSlotClick: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .aspectRatio(0.68f)
            .clip(RoundedCornerShape(16.dp))
    ) {
        PitchBackground(Modifier.matchParentSize())
        val w = maxWidth
        val h = maxHeight
        formation.slots.forEachIndexed { index, spec ->
            SlotMarker(
                label = spec.label,
                player = playerForSlot(index),
                isGoalkeeper = index == 0,
                onClick = onSlotClick?.let { click -> { click(index) } },
                modifier = Modifier
                    .offset(x = w * spec.x - SlotWidth / 2, y = h * spec.y - CircleSize / 2)
                    .width(SlotWidth),
            )
        }
    }
}

@Composable
private fun SlotMarker(
    label: String,
    player: FieldPlayer?,
    isGoalkeeper: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val teamColors = LocalTeamColors.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (player == null) {
            PlayerCircle(
                text = if (onClick != null) "+" else "",
                fill = Color.White.copy(alpha = 0.25f),
                textColor = Color.White,
                onClick = onClick,
                fontSize = 24,
            )
        } else {
            PlayerToken(
                player = player,
                fill = if (isGoalkeeper) GoalkeeperColor else teamColors.primary,
                textColor = teamColors.playerText,
                onClick = onClick,
            )
        }
        if (player == null) {
            Spacer(Modifier.height(2.dp))
            FieldLabel(label, Color.Black.copy(alpha = 0.35f), Color.White, bold = false)
        }
    }
}

/**
 * Ficha de un jugador tal como se ve en el campo: círculo con el dorsal y su nombre debajo.
 * Si el color del texto no se lee sobre el relleno, se usa un tono oscuro o claro que sí.
 */
@Composable
fun PlayerToken(
    player: FieldPlayer,
    fill: Color,
    textColor: Color,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val readable = if (contrastRatio(fill, textColor) >= 2.5f) {
        textColor
    } else if (contrastRatio(fill, Color(0xFF1A1A1A)) >= contrastRatio(fill, Color.White)) {
        Color(0xFF1A1A1A)
    } else {
        Color.White
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        PlayerCircle(
            text = player.number?.toString() ?: player.name.take(2).uppercase(),
            fill = fill,
            textColor = readable,
            onClick = onClick,
            fontSize = 18,
        )
        Spacer(Modifier.height(2.dp))
        FieldLabel(player.name, fill.copy(alpha = 0.9f), readable, bold = true)
    }
}

@Composable
private fun PlayerCircle(text: String, fill: Color, textColor: Color, onClick: (() -> Unit)?, fontSize: Int) {
    Box(
        Modifier
            .size(CircleSize)
            .clip(CircleShape)
            .background(fill)
            .border(2.dp, Color.White, CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = textColor, fontWeight = FontWeight.Bold, fontSize = fontSize.sp)
    }
}

@Composable
private fun FieldLabel(text: String, background: Color, color: Color, bold: Boolean) {
    Text(
        text = text,
        color = color,
        fontSize = 12.sp,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .widthIn(max = SlotWidth)
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

@Composable
private fun PitchBackground(modifier: Modifier) {
    Canvas(modifier) {
        val stripes = 10
        val stripeH = size.height / stripes
        for (i in 0 until stripes) {
            drawRect(
                color = if (i % 2 == 0) PitchGreen else PitchGreenDark,
                topLeft = Offset(0f, i * stripeH),
                size = Size(size.width, stripeH),
            )
        }
        val line = Color.White.copy(alpha = 0.8f)
        val sw = 2.dp.toPx()
        val stroke = Stroke(width = sw)
        val m = 12.dp.toPx()
        val innerW = size.width - 2 * m
        val innerH = size.height - 2 * m

        // Bandas y líneas de fondo
        drawRect(line, Offset(m, m), Size(innerW, innerH), style = stroke)
        // Medio campo
        drawLine(line, Offset(m, size.height / 2), Offset(size.width - m, size.height / 2), sw)
        drawCircle(line, radius = size.width * 0.14f, center = center, style = stroke)
        drawCircle(line, radius = sw * 1.6f, center = center)

        // Áreas
        val areaW = innerW * 0.6f
        val areaH = innerH * 0.15f
        drawRect(line, Offset((size.width - areaW) / 2, m), Size(areaW, areaH), style = stroke)
        drawRect(line, Offset((size.width - areaW) / 2, size.height - m - areaH), Size(areaW, areaH), style = stroke)

        // Puntos de penalti
        drawCircle(line, radius = sw * 1.4f, center = Offset(size.width / 2, m + innerH * 0.11f))
        drawCircle(line, radius = sw * 1.4f, center = Offset(size.width / 2, size.height - m - innerH * 0.11f))

        // Porterías
        val goalW = innerW * 0.24f
        val goalDepth = 7.dp.toPx()
        drawRect(line, Offset((size.width - goalW) / 2, m - goalDepth), Size(goalW, goalDepth), style = stroke)
        drawRect(line, Offset((size.width - goalW) / 2, size.height - m), Size(goalW, goalDepth), style = stroke)
    }
}
