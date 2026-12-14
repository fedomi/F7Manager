package com.f7manager.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.f7manager.data.Match
import com.f7manager.data.MatchPlayer
import com.f7manager.model.Formations
import com.f7manager.ui.MatchDetailViewModel
import com.f7manager.ui.components.CrestImage
import com.f7manager.ui.components.FieldPlayer
import com.f7manager.ui.components.FootballField
import com.f7manager.ui.components.NumberBadge
import com.f7manager.ui.components.Stepper
import com.f7manager.ui.addMatchToCalendar
import com.f7manager.ui.components.formatDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchDetailScreen(
    vm: MatchDetailViewModel,
    teamName: String,
    crestPath: String?,
    onBack: () -> Unit,
    onEditLineup: () -> Unit,
) {
    val match by vm.match.collectAsStateWithLifecycle()
    val players by vm.players.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(match?.let { "vs ${it.rival}" } ?: "Partido") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
                    }
                },
                actions = {
                    if (match?.closed == false) {
                        IconButton(onClick = onEditLineup) {
                            Icon(Icons.Default.Edit, contentDescription = "Editar convocatoria y alineación")
                        }
                    }
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Borrar partido")
                    }
                },
            )
        },
    ) { padding ->
        val m = match
        if (m == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        val starters = players.filter { it.starter && it.slot != null }
        val bench = players.filter { !it.starter || it.slot == null }
        val bySlot = starters.associateBy { it.slot }
        val formation = Formations.byName(m.formation)

        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                (m.round?.let { "Jornada $it · " } ?: "") + formatDateTime(m.dateMillis) +
                    (m.home?.let { if (it) " · Local" else " · Visitante" } ?: "") +
                    " · ${players.size} convocados",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            m.location?.let {
                Text("📍 $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (vm.editing) {
                ResultEditor(vm, players, teamName, m.rival)
            } else {
                ResultCard(
                    m,
                    teamName,
                    crestPath,
                    onEdit = { vm.startEditing() },
                    onEditLineup = onEditLineup,
                    onAddToCalendar = { addMatchToCalendar(context, m.rival, teamName, m.dateMillis, m.location, m.round) },
                )
                val scorers = players.filter { it.goals > 0 }.sortedByDescending { it.goals }
                if (m.closed && scorers.isNotEmpty()) {
                    Text("Goleadores", style = MaterialTheme.typography.titleMedium)
                    Card(Modifier.fillMaxWidth()) {
                        scorers.forEachIndexed { i, p ->
                            if (i > 0) HorizontalDivider()
                            ListItem(
                                headlineContent = { Text(p.playerName) },
                                leadingContent = { NumberBadge(p.playerNumber) },
                                trailingContent = {
                                    Text("⚽ × ${p.goals}", style = MaterialTheme.typography.titleMedium)
                                },
                            )
                        }
                    }
                }
            }

            Text("Titulares · ${formation.name}", style = MaterialTheme.typography.titleMedium)
            FootballField(
                formation = formation,
                playerForSlot = { slot -> bySlot[slot]?.let { FieldPlayer(it.playerName, it.playerNumber) } },
                onSlotClick = null,
            )

            Text("Suplentes (${bench.size})", style = MaterialTheme.typography.titleMedium)
            if (bench.isEmpty()) {
                Text("Ninguno.", style = MaterialTheme.typography.bodyMedium)
            } else {
                Card(Modifier.fillMaxWidth()) {
                    bench.forEachIndexed { i, p ->
                        if (i > 0) HorizontalDivider()
                        ListItem(
                            headlineContent = { Text(p.playerName) },
                            leadingContent = { NumberBadge(p.playerNumber) },
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        val withEvent = vm.canDeleteEvent
        var deleteEvent by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Borrar partido") },
            text = {
                Column {
                    Text("Se borrará el partido y sus goles. Esta acción no se puede deshacer.")
                    if (withEvent) {
                        Row(
                            Modifier.fillMaxWidth().clickable { deleteEvent = !deleteEvent }.padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = deleteEvent, onCheckedChange = { deleteEvent = it })
                            Text("¿Borrar también el evento del calendario?")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.delete(withEvent && deleteEvent, onBack)
                }) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun ResultCard(
    match: Match,
    teamName: String,
    crestPath: String?,
    onEdit: () -> Unit,
    onEditLineup: () -> Unit,
    onAddToCalendar: () -> Unit,
) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (match.closed) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CrestImage(crestPath, teamName, size = 32.dp, showFallback = false)
                        if (crestPath != null) Spacer(Modifier.width(6.dp))
                        Text(teamName, textAlign = TextAlign.End, maxLines = 2)
                    }
                    Text(
                        "  ${match.goalsFor} - ${match.goalsAgainst}  ",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(match.rival, Modifier.weight(1f), maxLines = 2)
                }
                resultLabel(match)?.let {
                    Text(it, color = resultColor(match) ?: MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onEdit) { Text("Editar resultado") }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CrestImage(crestPath, teamName, size = 32.dp, showFallback = false)
                    if (crestPath != null) Spacer(Modifier.width(8.dp))
                    Text("$teamName vs ${match.rival}", style = MaterialTheme.typography.titleMedium)
                }
                Text("Partido pendiente", style = MaterialTheme.typography.titleSmall)
                Text("Cuando termine, ciérralo con el resultado y los goleadores.", textAlign = TextAlign.Center)
                Button(onClick = onEdit) { Text("Cerrar partido") }
                OutlinedButton(onClick = onEditLineup) { Text("Editar convocatoria y alineación") }
                TextButton(onClick = onAddToCalendar) { Text("📅  Añadir a Google Calendar") }
            }
        }
    }
}

@Composable
private fun ResultEditor(vm: MatchDetailViewModel, players: List<MatchPlayer>, teamName: String, rival: String) {
    val tooMany = vm.assignedGoals > vm.goalsFor
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Resultado", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(teamName, Modifier.weight(1f))
                Stepper(vm.goalsFor, { vm.goalsFor = it })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(rival, Modifier.weight(1f))
                Stepper(vm.goalsAgainst, { vm.goalsAgainst = it })
            }
            HorizontalDivider()
            Text("Goleadores", style = MaterialTheme.typography.titleMedium)
            Text(
                "Goles asignados: ${vm.assignedGoals} de ${vm.goalsFor}" +
                    if (!tooMany && vm.assignedGoals < vm.goalsFor) " (el resto quedará sin goleador, p. ej. en propia)" else "",
                style = MaterialTheme.typography.bodySmall,
                color = if (tooMany) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (tooMany) {
                Text(
                    "Hay más goles asignados que goles a favor.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            players.forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NumberBadge(p.playerNumber)
                    Text(p.playerName, Modifier.weight(1f).padding(start = 12.dp))
                    Stepper(vm.scorers[p.playerId] ?: 0, { v -> vm.changeScorer(p.playerId, v - (vm.scorers[p.playerId] ?: 0)) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { vm.cancelEditing() }, modifier = Modifier.weight(1f)) { Text("Cancelar") }
                Button(onClick = { vm.saveResult() }, enabled = !tooMany, modifier = Modifier.weight(1f)) {
                    Text("Guardar")
                }
            }
        }
    }
}
