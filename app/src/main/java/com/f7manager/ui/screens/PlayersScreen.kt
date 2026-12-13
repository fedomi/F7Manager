package com.f7manager.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.f7manager.data.Player
import com.f7manager.ui.AppViewModel
import com.f7manager.ui.components.ConfirmDialog
import com.f7manager.ui.components.NumberBadge
import com.f7manager.ui.components.PlayerDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayersScreen(vm: AppViewModel) {
    val stats by vm.playerStats.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Player?>(null) }
    var deleting by remember { mutableStateOf<Player?>(null) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Jugadores (${stats.size})") }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Añadir") },
            )
        },
    ) { padding ->
        if (stats.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Todavía no hay jugadores. Pulsa «Añadir».")
            }
        } else {
            LazyColumn(
                Modifier.padding(padding),
                contentPadding = PaddingValues(bottom = 88.dp),
            ) {
                items(stats, key = { it.player.id }) { s ->
                    val goals = if (s.goals == 1) "1 gol" else "${s.goals} goles"
                    val games = if (s.matchesPlayed == 1) "1 partido" else "${s.matchesPlayed} partidos"
                    ListItem(
                        headlineContent = { Text(s.player.name) },
                        supportingContent = {
                            Text(
                                "${s.player.position.label} · $games · $goals",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        leadingContent = { NumberBadge(s.player.number) },
                        trailingContent = {
                            IconButton(onClick = { deleting = s.player }) {
                                Icon(Icons.Default.Delete, contentDescription = "Borrar")
                            }
                        },
                        modifier = Modifier.clickable { editing = s.player },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    if (adding) {
        PlayerDialog(
            initial = null,
            onDismiss = { adding = false },
            onConfirm = { name, number, position ->
                vm.addPlayer(name, number, position)
                adding = false
            },
        )
    }
    editing?.let { player ->
        PlayerDialog(
            initial = player,
            onDismiss = { editing = null },
            onConfirm = { name, number, position ->
                vm.updatePlayer(player.copy(name = name, number = number, position = position))
                editing = null
            },
        )
    }
    deleting?.let { player ->
        ConfirmDialog(
            title = "Borrar jugador",
            message = "¿Seguro que quieres borrar a ${player.name}? Los partidos ya jugados conservarán su nombre.",
            confirmText = "Borrar",
            onConfirm = {
                vm.deletePlayer(player)
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}
