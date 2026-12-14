package com.f7manager.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.f7manager.data.CalendarSync
import com.f7manager.data.DeviceCalendar
import com.f7manager.ui.AppViewModel
import kotlinx.coroutines.launch

/**
 * Flujo "Añadir pendientes a Google Calendar": pide permiso de calendario, deja elegir
 * el calendario y crea o actualiza los eventos. Devuelve la acción que lo inicia.
 */
@Composable
fun rememberPendingCalendarSync(vm: AppViewModel, onMessage: (String) -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    var calendars by remember { mutableStateOf<List<DeviceCalendar>?>(null) }

    fun showCalendars() {
        scope.launch {
            val list = vm.calendar.writableCalendars()
            if (list.isEmpty()) onMessage("No hay ningún calendario en el que se pueda escribir") else calendars = list
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) {
            showCalendars()
        } else {
            onMessage("Sin permiso de calendario no se pueden crear los eventos. Puedes darlo en Ajustes › Apps › F7 Manager.")
        }
    }

    calendars?.let { list ->
        CalendarPickerDialog(
            calendars = list,
            preselectedId = vm.calendar.preferredCalendarId,
            onPick = { cal ->
                calendars = null
                scope.launch {
                    val (created, updated) = vm.syncPendingToCalendar(cal.id)
                    onMessage(
                        if (created + updated == 0) "No hay partidos pendientes con fecha futura"
                        else "$created eventos creados, $updated actualizados en ${cal.name}"
                    )
                }
            },
            onDismiss = { calendars = null },
        )
    }

    return {
        if (vm.calendar.hasPermission) showCalendars() else permission.launch(CalendarSync.PERMISSIONS)
    }
}

@Composable
private fun CalendarPickerDialog(
    calendars: List<DeviceCalendar>,
    preselectedId: Long?,
    onPick: (DeviceCalendar) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by remember {
        mutableStateOf(calendars.firstOrNull { it.id == preselectedId } ?: calendars.first())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Elegir calendario") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Se crearán eventos \"⚽ Rival\" para los partidos pendientes con fecha futura.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                calendars.forEach { cal ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { selected = cal }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = cal.id == selected.id, onClick = { selected = cal })
                        Column {
                            Text(cal.name)
                            if (cal.account.isNotBlank() && cal.account != cal.name) {
                                Text(cal.account, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(selected) }) { Text("Añadir eventos") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
