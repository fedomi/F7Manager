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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
    val fill = when {
        player == null -> Color.White.copy(alpha = 0.25f)
        isGoalkeeper -> GoalkeeperColor
        else -> MaterialTheme.colorScheme.primary
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(CircleSize)
                .clip(CircleShape)
                .background(fill)
                .border(2.dp, Color.White, CircleShape)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = when {
                    player == null -> if (onClick != null) "+" else ""
                    player.number != null -> player.number.toString()
                    else -> player.name.take(2).uppercase()
                },
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = if (player == null) 24.sp else 18.sp,
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = player?.name ?: label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = if (player != null) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.35f))
                .padding(horizontal = 6.dp, vertical = 1.dp),
        )
    }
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
