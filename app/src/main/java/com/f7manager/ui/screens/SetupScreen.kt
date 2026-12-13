package com.f7manager.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.f7manager.data.Player
import com.f7manager.data.PlayerPosition
import com.f7manager.ui.components.CrestImage
import com.f7manager.ui.components.NumberBadge
import com.f7manager.ui.components.PositionSelector

/** Primer arranque: nombre del equipo y alta de jugadores. */
@Composable
fun SetupScreen(
    players: List<Player>,
    crestPath: String?,
    crestBusy: Boolean,
    onPickCrest: (Uri) -> Unit,
    onRemoveCrest: () -> Unit,
    onAddPlayer: (String, Int?, PlayerPosition) -> Unit,
    onDeletePlayer: (Player) -> Unit,
    onFinish: (teamName: String) -> Unit,
) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var teamName by rememberSaveable { mutableStateOf("") }

    BackHandler(enabled = step == 1) { step = 0 }
    val pickCrest = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPickCrest(uri)
    }

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(24.dp)
    ) {
        if (step == 0) {
            Spacer(Modifier.weight(1f))
            if (crestPath != null) {
                CrestImage(crestPath, teamName, size = 88.dp, modifier = Modifier.align(Alignment.CenterHorizontally))
            } else {
                Text("⚽", fontSize = 64.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Crea tu equipo",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "Empieza poniéndole nombre. Después añadirás a tus jugadores.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            Spacer(Modifier.height(24.dp))
            OutlinedTextField(
                value = teamName,
                onValueChange = { teamName = it },
                label = { Text("Nombre del equipo") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (crestBusy) {
                    CircularProgressIndicator(Modifier.size(24.dp))
                } else {
                    TextButton(onClick = {
                        pickCrest.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text(if (crestPath == null) "Añadir escudo (opcional)" else "Cambiar escudo") }
                    if (crestPath != null) {
                        TextButton(onClick = onRemoveCrest) { Text("Quitar") }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { step = 1 },
                enabled = teamName.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Siguiente") }
            Spacer(Modifier.weight(1.5f))
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (crestPath != null) {
                    CrestImage(crestPath, teamName, size = 28.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(teamName.trim(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Text("Añade a tus jugadores", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            QuickAddPlayer(onAdd = onAddPlayer)
            Spacer(Modifier.height(12.dp))
            Text(
                "Jugadores (${players.size})",
                style = MaterialTheme.typography.titleMedium,
            )
            LazyColumn(Modifier.weight(1f)) {
                items(players, key = { it.id }) { p ->
                    ListItem(
                        headlineContent = { Text(p.name) },
                        supportingContent = { Text(p.position.label) },
                        leadingContent = { NumberBadge(p.number) },
                        trailingContent = {
                            IconButton(onClick = { onDeletePlayer(p) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Borrar")
                            }
                        },
                    )
                    HorizontalDivider()
                }
            }
            Text(
                "Para fútbol 7 necesitas al menos 7. Podrás añadir más cuando quieras.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            Row(Modifier.fillMaxWidth().imePadding(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { step = 0 }, modifier = Modifier.weight(1f)) { Text("Atrás") }
                Button(onClick = { onFinish(teamName.trim()) }, modifier = Modifier.weight(1f)) {
                    Text("Empezar")
                }
            }
        }
    }
}

@Composable
private fun QuickAddPlayer(onAdd: (String, Int?, PlayerPosition) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var number by rememberSaveable { mutableStateOf("") }
    var position by rememberSaveable { mutableStateOf(PlayerPosition.MEDIO) }
    Card {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = number,
                    onValueChange = { v -> number = v.filter(Char::isDigit).take(2) },
                    label = { Text("Dorsal") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(88.dp),
                )
            }
            PositionSelector(position, { position = it })
            TextButton(
                onClick = {
                    onAdd(name.trim(), number.toIntOrNull(), position)
                    name = ""
                    number = ""
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.align(Alignment.End),
            ) { Text("Añadir jugador") }
        }
    }
}
