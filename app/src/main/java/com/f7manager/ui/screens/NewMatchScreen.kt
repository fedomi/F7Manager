package com.f7manager.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.f7manager.model.Formations
import com.f7manager.ui.NewMatchViewModel
import com.f7manager.ui.components.FieldPlayer
import com.f7manager.ui.components.FootballField
import com.f7manager.ui.components.FormationSelector
import com.f7manager.ui.components.NumberBadge
import com.f7manager.ui.components.PickerOption
import com.f7manager.ui.components.PlayerPickerSheet
import com.f7manager.ui.addMatchToCalendar
import com.f7manager.ui.components.formatDate
import com.f7manager.ui.components.formatDateTime
import com.f7manager.ui.components.formatTime
import com.f7manager.ui.components.hourOf
import com.f7manager.ui.components.minuteOf
import com.f7manager.ui.components.toDatePickerMillis
import com.f7manager.ui.components.withPickedDate
import com.f7manager.ui.components.withTime

/** Asistente de nuevo partido: 1) rival y convocados, 2) titulares. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewMatchScreen(vm: NewMatchViewModel, teamName: String, onBack: () -> Unit, onCreated: (Long) -> Unit) {
    val context = LocalContext.current
    BackHandler(enabled = vm.step == 1) { vm.step = 0 }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val prefix = if (vm.isEditing) "Editar partido" else "Nuevo partido"
                    Text(if (vm.step == 0) "$prefix · Convocatoria" else "$prefix · Titulares")
                },
                navigationIcon = {
                    IconButton(onClick = { if (vm.step == 1) vm.step = 0 else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (vm.step == 0) {
                        Button(
                            onClick = { vm.step = 1 },
                            enabled = vm.loaded && vm.rival.isNotBlank() && vm.called.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Siguiente: elegir titulares") }
                    } else {
                        OutlinedButton(onClick = { vm.step = 0 }, modifier = Modifier.weight(1f)) {
                            Text("Atrás")
                        }
                        Button(
                            onClick = {
                                vm.save { id ->
                                    if (vm.addToCalendar) addMatchToCalendar(context, vm.rival, teamName, vm.dateMillis, vm.location)
                                    onCreated(id)
                                }
                            },
                            enabled = !vm.saving,
                            modifier = Modifier.weight(1f),
                        ) { Text(if (vm.isEditing) "Guardar cambios" else "Crear partido") }
                    }
                }
            }
        },
    ) { padding ->
        if (!vm.loaded) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (vm.step == 0) {
            CallUpStep(vm, Modifier.padding(padding))
        } else {
            StartersStep(vm, Modifier.padding(padding))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CallUpStep(vm: NewMatchViewModel, modifier: Modifier) {
    var pickingDate by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = vm.rival,
                onValueChange = { vm.rival = it },
                label = { Text("Nombre del rival") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = vm.location,
                onValueChange = { vm.location = it },
                label = { Text("Instalación (opcional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickingDate = true }) {
                    Icon(Icons.Default.DateRange, contentDescription = null)
                    Text("  " + formatDate(vm.dateMillis))
                }
                OutlinedButton(onClick = { pickingTime = true }) {
                    Text("🕘  " + formatTime(vm.dateMillis))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Convocados (${vm.called.size}/${vm.players.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { vm.setAllCalled(true) }) { Text("Todos") }
                TextButton(onClick = { vm.setAllCalled(false) }) { Text("Ninguno") }
            }
        }
        if (vm.players.isEmpty()) {
            Text(
                "No tienes jugadores. Añádelos primero en la pestaña Jugadores.",
                modifier = Modifier.padding(16.dp),
            )
        }
        LazyColumn(Modifier.weight(1f)) {
            items(vm.players, key = { it.id }) { p ->
                val checked = p.id in vm.called
                ListItem(
                    headlineContent = { Text(p.name) },
                    supportingContent = { Text(p.position.label) },
                    leadingContent = { NumberBadge(p.number) },
                    trailingContent = { Checkbox(checked = checked, onCheckedChange = { vm.toggleCalled(p.id) }) },
                    modifier = Modifier.clickable { vm.toggleCalled(p.id) },
                )
                HorizontalDivider()
            }
        }
    }

    if (pickingDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = toDatePickerMillis(vm.dateMillis))
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { vm.dateMillis = withPickedDate(vm.dateMillis, it) }
                    pickingDate = false
                }) { Text("Aceptar") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancelar") } },
        ) {
            DatePicker(state = state)
        }
    }

    if (pickingTime) {
        val state = rememberTimePickerState(
            initialHour = hourOf(vm.dateMillis),
            initialMinute = minuteOf(vm.dateMillis),
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            title = { Text("Hora del partido") },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    vm.dateMillis = withTime(vm.dateMillis, state.hour, state.minute)
                    pickingTime = false
                }) { Text("Aceptar") }
            },
            dismissButton = { TextButton(onClick = { pickingTime = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun StartersStep(vm: NewMatchViewModel, modifier: Modifier) {
    var pickingSlot by remember { mutableStateOf<Int?>(null) }
    val formation = Formations.byName(vm.formationName)
    val calledPlayers = vm.players.filter { it.id in vm.called }
    val byId = calledPlayers.associateBy { it.id }
    val slotOfPlayer = vm.starters.entries.associate { (slot, id) -> id to slot }
    val bench = calledPlayers.filter { it.id !in slotOfPlayer }

    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("vs ${vm.rival.trim()} · ${formatDateTime(vm.dateMillis)}", style = MaterialTheme.typography.titleMedium)
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { vm.addToCalendar = !vm.addToCalendar },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = vm.addToCalendar, onCheckedChange = { vm.addToCalendar = it })
            Text("Crear evento en Google Calendar")
        }
        Text("Formación", style = MaterialTheme.typography.titleSmall)
        FormationSelector(selected = formation.name, onSelect = { vm.formationName = it })
        FootballField(
            formation = formation,
            playerForSlot = { slot -> vm.starters[slot]?.let(byId::get)?.let { FieldPlayer(it.name, it.number) } },
            onSlotClick = { pickingSlot = it },
        )
        Text(
            "Titulares: ${vm.starters.size}/7 · pulsa un puesto para elegir entre los convocados.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("Suplentes convocados (${bench.size})", style = MaterialTheme.typography.titleMedium)
        if (bench.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                bench.forEachIndexed { i, p ->
                    if (i > 0) HorizontalDivider()
                    ListItem(
                        headlineContent = { Text(p.name) },
                        supportingContent = { Text(p.position.label) },
                        leadingContent = { NumberBadge(p.number) },
                    )
                }
            }
        } else {
            Text("Ninguno.", style = MaterialTheme.typography.bodyMedium)
        }
    }

    pickingSlot?.let { slot ->
        val options = calledPlayers
            .map { p ->
                val s = slotOfPlayer[p.id]
                val where = when (s) {
                    null -> "Suplente"
                    slot -> "En este puesto"
                    else -> "Titular (${formation.slots[s].label})"
                }
                PickerOption(p.id, p.name, p.number, "${p.position.label} · $where")
            }
            .sortedBy { slotOfPlayer.containsKey(it.id) }
        PlayerPickerSheet(
            title = "Elegir jugador · ${formation.slots[slot].label}",
            options = options,
            selectedId = vm.starters[slot],
            onPick = { id ->
                vm.assign(slot, id)
                pickingSlot = null
            },
            onDismiss = { pickingSlot = null },
        )
    }
}
