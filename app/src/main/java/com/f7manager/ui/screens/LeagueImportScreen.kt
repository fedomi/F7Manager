package com.f7manager.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.f7manager.data.ImportAction
import com.f7manager.data.ImportPlan
import com.f7manager.ui.AppViewModel
import com.f7manager.ui.LeagueImportViewModel
import com.f7manager.ui.components.rememberPendingCalendarSync
import com.f7manager.ui.components.formatDateTime
import kotlinx.coroutines.launch

/** Vista previa e importación de los partidos de la liga. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeagueImportScreen(vm: LeagueImportViewModel, appVm: AppViewModel, onBack: () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val message: (String) -> Unit = { scope.launch { snackbar.showSnackbar(it) } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.loadFile(uri, message)
    }
    val syncCalendar = rememberPendingCalendarSync(appVm, message)
    val summary = ImportPlan.summarize(vm.plan)
    val pending = summary.created + summary.linked + summary.updated

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Partidos de la liga") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás") }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (vm.imported != null || pending == 0) {
                        OutlinedButton(onClick = syncCalendar, modifier = Modifier.fillMaxWidth()) {
                            Text("📅  Añadir pendientes a Google Calendar")
                        }
                    }
                    Button(
                        onClick = {
                            vm.import { s ->
                                message("${s.created} creados, ${s.linked + s.updated} actualizados")
                            }
                        },
                        enabled = vm.fixtures != null && pending > 0 && !vm.busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (pending > 0) "Importar ($pending)" else "Todo importado") }
                }
            }
        },
    ) { padding ->
        val data = vm.fixtures
        if (data == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                val e = vm.error
                if (e != null) Text(e) else CircularProgressIndicator()
            }
            return@Scaffold
        }
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(data.team, style = MaterialTheme.typography.titleMedium)
                Text(
                    listOf(data.league, data.group).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "${summary.created} nuevos · ${summary.linked + summary.updated} se actualizarán · " +
                        "${summary.unchanged} ya importados",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    "Los jugados se crean cerrados con su resultado; los pendientes, abiertos y sin convocados. " +
                        "Si ya tenías un partido ese día contra ese rival, se completa en vez de duplicarlo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                TextButton(onClick = { picker.launch(arrayOf("application/json", "text/plain", "*/*")) }) {
                    Text("Cargar archivo JSON…")
                }
            }
            items(vm.plan, key = { it.fixture.key }) { p -> FixtureRow(p) }
        }
    }
}

@Composable
private fun FixtureRow(p: ImportPlan) {
    val f = p.fixture
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("J${f.round} · vs ${f.rival}", style = MaterialTheme.typography.titleSmall)
                Text(
                    formatDateTime(f.startMillis) + " · " + if (f.home) "Local" else "Visitante",
                    style = MaterialTheme.typography.bodySmall,
                )
                f.venue?.let {
                    Text("📍 $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                if (f.played) {
                    Text("${f.goalsFor} - ${f.goalsAgainst}", fontWeight = FontWeight.Bold)
                }
                Text(
                    when (p.action) {
                        ImportAction.CREATE -> "Nuevo"
                        ImportAction.LINK -> "Se completará"
                        ImportAction.UPDATE -> "Se actualizará"
                        ImportAction.UNCHANGED -> "Importado"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (p.action == ImportAction.UNCHANGED) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
