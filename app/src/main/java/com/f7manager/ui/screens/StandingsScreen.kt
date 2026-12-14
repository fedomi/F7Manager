package com.f7manager.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.f7manager.data.StandingRow
import com.f7manager.data.StandingsGroup
import com.f7manager.ui.StandingsViewModel
import com.f7manager.ui.formatIsoDay
import com.f7manager.ui.theme.DrawColor
import com.f7manager.ui.theme.LossColor
import com.f7manager.ui.theme.WinColor
import kotlinx.coroutines.launch
import java.text.Normalizer

/** Grupo que se muestra por defecto. */
const val DEFAULT_STANDINGS_GROUP = "LUNES HORTALEZA-MANOTERAS"

private val PosWidth = 26.dp
private val StatWidth = 24.dp
private val GoalsWidth = 28.dp
private val PtsWidth = 32.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StandingsScreen(vm: StandingsViewModel, teamName: String) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.import(uri) { msg -> scope.launch { snackbar.showSnackbar(msg) } }
    }
    var selectedGroup by rememberSaveable { mutableStateOf(DEFAULT_STANDINGS_GROUP) }
    var menuOpen by remember { mutableStateOf(false) }
    val update = { vm.update(context) { msg -> scope.launch { snackbar.showSnackbar(msg) } } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Clasificación") },
                actions = {
                    if (vm.updating) {
                        CircularProgressIndicator(Modifier.padding(horizontal = 12.dp).size(24.dp), strokeWidth = 2.dp)
                    } else {
                        TextButton(onClick = update) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Text(" Actualizar")
                        }
                    }
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Más opciones")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Cargar archivo JSON…") },
                            onClick = {
                                menuOpen = false
                                picker.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val data = vm.standings
        if (data == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                val error = vm.loadError
                if (error != null) Text(error) else CircularProgressIndicator()
            }
            return@Scaffold
        }
        val group: StandingsGroup = data.groups.firstOrNull { it.name == selectedGroup }
            ?: data.groups.firstOrNull { it.name == DEFAULT_STANDINGS_GROUP }
            ?: data.groups.first()

        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                listOf(data.league, data.tournament).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.titleMedium,
            )
            data.updated?.let {
                Text(
                    "Actualizado: ${formatIsoDay(it)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (data.groups.size > 1) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    data.groups.forEach { g ->
                        FilterChip(
                            selected = g.name == group.name,
                            onClick = { selectedGroup = g.name },
                            label = { Text(g.name) },
                        )
                    }
                }
            } else {
                Text(group.name, style = MaterialTheme.typography.titleSmall)
            }

            Card(Modifier.fillMaxWidth()) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val showGoals = maxWidth >= 380.dp
                    Column(Modifier.padding(vertical = 4.dp)) {
                        HeaderRow(showGoals)
                        HorizontalDivider()
                        group.rows.forEachIndexed { i, row ->
                            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            StandingRowView(row, isMine = isSameTeam(row.team, teamName), showGoals = showGoals)
                        }
                    }
                }
            }
            Text(
                "V victoria · E empate · D derrota (últimos partidos, del más antiguo al más reciente)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Se actualiza sola cada martes a las 13:00. Pulsa «Actualizar» para traer los datos al momento.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            data.source?.let { url ->
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                }) { Text("Fuente: " + (Uri.parse(url).host ?: url).removePrefix("www.")) }
            }
        }
    }
}

@Composable
private fun HeaderRow(showGoals: Boolean) {
    val style = MaterialTheme.typography.labelSmall.copy(
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Cell("#", PosWidth, style)
        Text("Equipo", Modifier.weight(1f), style = style)
        Cell("PJ", StatWidth, style)
        Cell("G", StatWidth, style)
        Cell("E", StatWidth, style)
        Cell("P", StatWidth, style)
        if (showGoals) {
            Cell("GF", GoalsWidth, style)
            Cell("GC", GoalsWidth, style)
        }
        Cell("DG", GoalsWidth, style)
        Cell("Pts", PtsWidth, style)
    }
}

@Composable
private fun StandingRowView(row: StandingRow, isMine: Boolean, showGoals: Boolean) {
    val weight = if (isMine) FontWeight.Bold else FontWeight.Normal
    val color = if (isMine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    val style = MaterialTheme.typography.bodySmall.copy(fontWeight = weight, color = color)
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (isMine) Modifier.background(MaterialTheme.colorScheme.primaryContainer) else Modifier)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cell(row.position.toString(), PosWidth, style.copy(fontWeight = FontWeight.Bold))
        Column(Modifier.weight(1f).padding(end = 4.dp)) {
            Text(row.team, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (row.lastResults.isNotEmpty()) {
                Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    row.lastResults.forEach { ResultDot(it) }
                }
            }
        }
        Cell(row.played.toString(), StatWidth, style)
        Cell(row.won.toString(), StatWidth, style)
        Cell(row.drawn.toString(), StatWidth, style)
        Cell(row.lost.toString(), StatWidth, style)
        if (showGoals) {
            Cell(row.goalsFor.toString(), GoalsWidth, style)
            Cell(row.goalsAgainst.toString(), GoalsWidth, style)
        }
        Cell(if (row.goalDifference > 0) "+${row.goalDifference}" else row.goalDifference.toString(), GoalsWidth, style)
        Cell(row.points.toString(), PtsWidth, style.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp))
    }
}

@Composable
private fun Cell(text: String, width: Dp, style: TextStyle) {
    Text(text, Modifier.width(width), style = style, textAlign = TextAlign.Center, maxLines = 1)
}

@Composable
private fun ResultDot(result: String) {
    val bg = when (result) {
        "V" -> WinColor
        "E" -> DrawColor
        "D" -> LossColor
        else -> Color.Gray
    }
    Box(
        Modifier.size(14.dp).clip(CircleShape).background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Text(result.take(1), color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold, lineHeight = 8.sp)
    }
}

private fun normalize(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase()
        .replace(Regex("\\s+"), " ")
        .trim()

/** El equipo del usuario: coincide si uno de los nombres contiene al otro (sin tildes ni mayúsculas). */
private fun isSameTeam(rowTeam: String, myTeam: String): Boolean {
    val a = normalize(rowTeam)
    val b = normalize(myTeam)
    if (a.length < 3 || b.length < 3) return a == b && a.isNotEmpty()
    return a.contains(b) || b.contains(a)
}

