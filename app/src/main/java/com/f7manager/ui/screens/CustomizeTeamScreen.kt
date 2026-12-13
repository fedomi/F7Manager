package com.f7manager.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.f7manager.data.Team
import com.f7manager.ui.AppViewModel
import com.f7manager.ui.components.CrestImage
import com.f7manager.ui.components.FieldPlayer
import com.f7manager.ui.components.PlayerToken
import com.f7manager.ui.theme.GoalkeeperColor
import com.f7manager.ui.theme.PitchGreen
import com.f7manager.ui.theme.contentColorFor
import com.f7manager.ui.theme.contrastRatio

/** Colores disponibles para el color principal del equipo. */
private val PrimaryPalette = listOf(
    Color(0xFF1B7F3B), // verde
    Color(0xFF66BB6A), // verde claro
    Color(0xFF1565C0), // azul
    Color(0xFF0D2A5C), // azul marino
    Color(0xFF4FC3F7), // celeste
    Color(0xFFC62828), // rojo
    Color(0xFF7B1F2B), // granate
    Color(0xFFF9A825), // amarillo
    Color(0xFFEF6C00), // naranja
    Color(0xFF6A1B9A), // morado
    Color(0xFF212121), // negro
    Color(0xFFE0E0E0), // blanco / gris claro
)

/** Colores para el texto de los jugadores: básicos más los de la paleta principal. */
private val TextPalette = (
    listOf(
        Color.White,
        Color(0xFF111111),
        Color(0xFFFFEB3B),
        Color(0xFFE53935),
        Color(0xFF1E88E5),
    ) + PrimaryPalette
    ).distinctBy { it.toArgb() }

/** Personalización del equipo: nombre, escudo y colores. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomizeTeamScreen(vm: AppViewModel, team: Team, onBack: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(team.name) }
    var primary by rememberSaveable { mutableIntStateOf(team.primaryColor) }
    var playerText by rememberSaveable { mutableIntStateOf(team.playerTextColor) }
    val pickCrest = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.changeCrest(uri)
    }
    val changed = name.trim() != team.name || primary != team.primaryColor || playerText != team.playerTextColor

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Personalizar equipo") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Button(
                    onClick = {
                        vm.saveTeamSettings(name.trim(), primary, playerText)
                        onBack()
                    },
                    enabled = name.isNotBlank() && changed,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp),
                ) { Text("Guardar") }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nombre del equipo") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Escudo", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                    if (vm.crestBusy) {
                        CircularProgressIndicator()
                    } else {
                        CrestImage(team.crestPath, name.ifBlank { team.name }, size = 72.dp)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(
                        onClick = { pickCrest.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !vm.crestBusy,
                    ) { Text("Elegir escudo") }
                    if (team.crestPath != null) {
                        TextButton(onClick = { vm.removeCrest() }, enabled = !vm.crestBusy) { Text("Quitar escudo") }
                    }
                }
            }
            Text(
                "El escudo se guarda al momento; el nombre y los colores, al pulsar Guardar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text("Color principal", style = MaterialTheme.typography.titleMedium)
            ColorPalette(PrimaryPalette, selected = primary, onSelect = { primary = it })

            Text("Color del texto del jugador", style = MaterialTheme.typography.titleMedium)
            ColorPalette(TextPalette, selected = playerText, onSelect = { playerText = it })

            Text("Vista previa", style = MaterialTheme.typography.titleMedium)
            Card(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PitchGreen)
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        PlayerToken(FieldPlayer("Jugador", 10), Color(primary), Color(playerText))
                        PlayerToken(FieldPlayer("Portero", 1), GoalkeeperColor, Color(playerText))
                    }
                }
            }
            if (contrastRatio(Color(primary), Color(playerText)) < 2.5f) {
                Text(
                    "Estos dos colores apenas se distinguen; en el campo se usará un tono que se lea mejor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPalette(colors: List<Color>, selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        colors.forEach { c ->
            val argb = c.toArgb()
            val isSelected = argb == selected
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(c)
                    .border(
                        width = if (isSelected) 3.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                        shape = CircleShape,
                    )
                    .clickable { onSelect(argb) },
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) Icon(Icons.Default.Check, contentDescription = "Seleccionado", tint = contentColorFor(c))
            }
        }
    }
}
