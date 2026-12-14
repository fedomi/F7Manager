package com.f7manager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.f7manager.data.Player
import com.f7manager.data.PlayerPosition
import com.f7manager.model.Formations
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale

private val spanish: Locale = Locale.forLanguageTag("es-ES")

fun formatDate(millis: Long): String =
    SimpleDateFormat("EEE d MMM yyyy", spanish).format(Date(millis))
        .replaceFirstChar { it.titlecase(spanish) }

/** "Lun 15 dic 2026 · 21:00" */
fun formatDateTime(millis: Long): String =
    formatDate(millis) + " · " + formatTime(millis)

/** "21:00" */
fun formatTime(millis: Long): String = SimpleDateFormat("HH:mm", spanish).format(Date(millis))

private fun localDateTime(millis: Long): LocalDateTime =
    LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault())

fun hourOf(millis: Long): Int = localDateTime(millis).hour
fun minuteOf(millis: Long): Int = localDateTime(millis).minute

/** El DatePicker trabaja con la medianoche UTC del día: convierte la fecha local a ese formato. */
fun toDatePickerMillis(millis: Long): Long =
    localDateTime(millis).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

/** Cambia el día de [millis] por el elegido en el DatePicker (medianoche UTC), manteniendo la hora local. */
fun withPickedDate(millis: Long, pickerUtcMillis: Long): Long {
    val day = Instant.ofEpochMilli(pickerUtcMillis).atZone(ZoneOffset.UTC).toLocalDate()
    return day.atTime(localDateTime(millis).toLocalTime().withSecond(0).withNano(0))
        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

/** Cambia la hora local de [millis]. */
fun withTime(millis: Long, hour: Int, minute: Int): Long =
    localDateTime(millis).toLocalDate().atTime(hour, minute)
        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

/** Hoy a las [hour]:00, hora local. */
fun todayAt(hour: Int): Long =
    LocalDate.now().atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

/** Círculo con el dorsal del jugador. */
@Composable
fun NumberBadge(number: Int?, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = number?.toString() ?: "–",
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun FormationSelector(selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Formations.all.forEach { f ->
            FilterChip(
                selected = f.name == selected,
                onClick = { onSelect(f.name) },
                label = { Text(f.name) },
            )
        }
    }
}

@Composable
fun PositionSelector(selected: PlayerPosition, onSelect: (PlayerPosition) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PlayerPosition.entries.forEach { p ->
            FilterChip(
                selected = p == selected,
                onClick = { onSelect(p) },
                label = { Text(p.short) },
            )
        }
    }
}

/** Selector numérico con botones − y +. */
@Composable
fun Stepper(value: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier, min: Int = 0) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClick = { onChange(value - 1) }, enabled = value > min) {
            Text("−", style = MaterialTheme.typography.titleLarge)
        }
        Text(
            value.toString(),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 36.dp),
        )
        FilledTonalIconButton(onClick = { onChange(value + 1) }) {
            Text("+", style = MaterialTheme.typography.titleLarge)
        }
    }
}

/** Diálogo para crear o editar un jugador. */
@Composable
fun PlayerDialog(
    initial: Player?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, number: Int?, position: PlayerPosition) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var number by remember { mutableStateOf(initial?.number?.toString() ?: "") }
    var position by remember { mutableStateOf(initial?.position ?: PlayerPosition.MEDIO) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nuevo jugador" else "Editar jugador") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = number,
                    onValueChange = { v -> number = v.filter(Char::isDigit).take(2) },
                    label = { Text("Dorsal (opcional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Posición", style = MaterialTheme.typography.labelLarge)
                PositionSelector(position, { position = it })
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim(), number.toIntOrNull(), position) },
                enabled = name.isNotBlank(),
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Opción de la lista de jugadores para un puesto. */
data class PickerOption(val id: Long, val name: String, val number: Int?, val detail: String)

/** Hoja inferior para elegir el jugador de un puesto del campo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerPickerSheet(
    title: String,
    options: List<PickerOption>,
    selectedId: Long?,
    onPick: (Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
            if (selectedId != null) {
                item {
                    ListItem(
                        headlineContent = { Text("Dejar el puesto vacío") },
                        leadingContent = { Icon(Icons.Default.Clear, contentDescription = null) },
                        modifier = Modifier.clickable { onPick(null) },
                    )
                }
            }
            if (options.isEmpty()) {
                item {
                    Text(
                        "No hay jugadores disponibles.",
                        modifier = Modifier.padding(24.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            items(options, key = { it.id }) { opt ->
                ListItem(
                    headlineContent = { Text(opt.name) },
                    supportingContent = { Text(opt.detail) },
                    leadingContent = { NumberBadge(opt.number) },
                    trailingContent = {
                        if (opt.id == selectedId) {
                            Icon(Icons.Default.Check, contentDescription = "Seleccionado")
                        }
                    },
                    modifier = Modifier.clickable { onPick(opt.id) },
                )
            }
        }
    }
}
