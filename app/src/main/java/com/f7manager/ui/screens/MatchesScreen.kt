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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
fun MatchesScreen(vm: AppViewModel, onNewMatch: () -> Unit, onOpenMatch: (Long) -> Unit) {
    val matches by vm.matches.collectAsStateWithLifecycle()
    val closed = matches.filter { it.closed }
    val wins = closed.count { (it.goalsFor ?: 0) > (it.goalsAgainst ?: 0) }
    val draws = closed.count { it.goalsFor == it.goalsAgainst }
    val losses = closed.size - wins - draws

    Scaffold(
        topBar = { TopAppBar(title = { Text("Partidos") }) },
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
                Text(
                    "Aún no hay partidos. Crea uno con «Nuevo partido».",
                    textAlign = TextAlign.Center,
                )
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
                Text("vs ${match.rival}", style = MaterialTheme.typography.titleMedium)
                Text(
                    formatDateTime(match.dateMillis) + " · " + match.formation,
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
