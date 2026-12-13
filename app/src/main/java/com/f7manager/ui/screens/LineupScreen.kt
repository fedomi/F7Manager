package com.f7manager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.f7manager.data.Team
import com.f7manager.model.Formations
import com.f7manager.ui.AppViewModel
import com.f7manager.ui.components.FieldPlayer
import com.f7manager.ui.components.FootballField
import com.f7manager.ui.components.FormationSelector
import com.f7manager.ui.components.NumberBadge
import com.f7manager.ui.components.PickerOption
import com.f7manager.ui.components.PlayerPickerSheet

/** Pantalla principal: campo con la alineación, formación y suplentes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LineupScreen(vm: AppViewModel, team: Team, onAddPlayers: () -> Unit) {
    val players by vm.players.collectAsStateWithLifecycle()
    val lineup by vm.lineup.collectAsStateWithLifecycle()
    val formation = Formations.byName(team.formation)
    val byId = players.associateBy { it.id }
    val slotOfPlayer = lineup.entries.associate { (slot, id) -> id to slot }
    val substitutes = players.filter { it.id !in slotOfPlayer }

    var pickingSlot by remember { mutableStateOf<Int?>(null) }
    var renaming by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(team.name) },
                actions = {
                    IconButton(onClick = { renaming = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Cambiar nombre del equipo")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (players.isEmpty()) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Aún no tienes jugadores", style = MaterialTheme.typography.titleMedium)
                        Text("Añade jugadores para poder colocarlos en el campo.")
                        Button(onClick = onAddPlayers) { Text("Añadir jugadores") }
                    }
                }
            }
            Text("Formación", style = MaterialTheme.typography.titleSmall)
            FormationSelector(selected = formation.name, onSelect = { vm.setFormation(it) })

            FootballField(
                formation = formation,
                playerForSlot = { slot -> lineup[slot]?.let(byId::get)?.let { FieldPlayer(it.name, it.number) } },
                onSlotClick = { pickingSlot = it },
            )
            Text(
                "Pulsa un puesto para elegir el jugador.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text("Suplentes (${substitutes.size})", style = MaterialTheme.typography.titleMedium)
            if (substitutes.isEmpty()) {
                Text(
                    if (players.isEmpty()) "Sin jugadores." else "Todos los jugadores están en el campo.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Card(Modifier.fillMaxWidth()) {
                    substitutes.forEachIndexed { i, p ->
                        if (i > 0) HorizontalDivider()
                        ListItem(
                            headlineContent = { Text(p.name) },
                            supportingContent = { Text(p.position.label) },
                            leadingContent = { NumberBadge(p.number) },
                        )
                    }
                }
            }
        }
    }

    pickingSlot?.let { slot ->
        val options = players
            .map { p ->
                val s = slotOfPlayer[p.id]
                val where = when (s) {
                    null -> "Suplente"
                    slot -> "En este puesto"
                    else -> "En el campo (${formation.slots[s].label})"
                }
                PickerOption(p.id, p.name, p.number, "${p.position.label} · $where")
            }
            .sortedBy { slotOfPlayer.containsKey(it.id) }
        PlayerPickerSheet(
            title = "Elegir jugador · ${formation.slots[slot].label}",
            options = options,
            selectedId = lineup[slot],
            onPick = { id ->
                vm.assignSlot(slot, id)
                pickingSlot = null
            },
            onDismiss = { pickingSlot = null },
        )
    }

    if (renaming) {
        var name by remember { mutableStateOf(team.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Nombre del equipo") },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(
                    onClick = { vm.renameTeam(name); renaming = false },
                    enabled = name.isNotBlank(),
                ) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancelar") } },
        )
    }
}
