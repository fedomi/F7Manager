package com.f7manager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.launch
import com.f7manager.ui.components.rememberPendingCalendarSync
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.f7manager.data.Match
import com.f7manager.ui.AppViewModel
import com.f7manager.ui.components.formatDateTime
import com.f7manager.ui.theme.DrawColor
import com.f7manager.ui.theme.LossColor
import com.f7manager.ui.theme.WinColor

fun resultColor(match: Match): Color? {
    val gf = match.goalsFor ?: return null
    val ga = match.goalsAgainst ?: return null
    return when {
        gf > ga -> WinColor
        gf < ga -> LossColor
        else -> DrawColor
    }
}

fun resultLabel(match: Match): String? {
    val gf = match.goalsFor ?: return null
    val ga = match.goalsAgainst ?: return null
    return when {
        gf > ga -> "Victoria"
        gf < ga -> "Derrota"
        else -> "Empate"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchesScreen(
    vm: AppViewModel,
    onNewMatch: () -> Unit,
    onOpenMatch: (Long) -> Unit,
    onImportLeague: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val syncCalendar = rememberPendingCalendarSync(vm) { msg -> scope.launch { snackbar.showSnackbar(msg) } }
    var menuOpen by remember { mutableStateOf(false) }
    val matches by vm.matches.collectAsStateWithLifecycle()
    val closed = matches.filter { it.closed }
    val wins = closed.count { (it.goalsFor ?: 0) > (it.goalsAgainst ?: 0) }
    val draws = closed.count { it.goalsFor == it.goalsAgainst }
    val losses = closed.size - wins - draws

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Partidos") },
                actions = {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Más opciones")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Importar partidos de la liga") },
                            onClick = { menuOpen = false; onImportLeague() },
                        )
                        DropdownMenuItem(
                            text = { Text("Añadir pendientes a Google Calendar") },
                            onClick = { menuOpen = false; syncCalendar() },
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewMatch,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Nuevo partido") },
            )
        },
    ) { padding ->
        if (matches.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Aún no hay partidos. Crea uno con «Nuevo partido» o importa los de la liga.",
                        textAlign = TextAlign.Center,
                    )
                    TextButton(onClick = onImportLeague) { Text("Importar partidos de la liga") }
                }
            }
        } else {
            LazyColumn(
                Modifier.padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (closed.isNotEmpty()) {
                    item {
                        Text(
                            "Balance: $wins V · $draws E · $losses D",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                }
                items(matches, key = { it.id }) { match ->
                    MatchCard(match, onClick = { onOpenMatch(match.id) })
                }
            }
        }
    }
}

@Composable
private fun MatchCard(match: Match, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("vs ${match.rival}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
                    match.home?.let { home ->
                        Text(
                            if (home) "Local" else "Visitante",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    (match.round?.let { "J$it · " } ?: "") + formatDateTime(match.dateMillis) +
                        if (match.round == null) " · " + match.formation else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (match.closed) {
                Text(
                    "${match.goalsFor} - ${match.goalsAgainst}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = resultColor(match) ?: MaterialTheme.colorScheme.onSurface,
                )
            } else {
                AssistChip(onClick = onClick, label = { Text("Pendiente") })
            }
        }
    }
}
