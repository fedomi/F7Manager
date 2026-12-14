package com.f7manager.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.widget.Toast

private const val GOOGLE_CALENDAR = "com.google.android.calendar"
private const val MATCH_DURATION_MS = 60 * 60 * 1000L

/**
 * Abre la pantalla de "nuevo evento" de Google Calendar (o de otra app de calendario)
 * ya rellena con el partido. No necesita permisos: el usuario confirma el evento en el calendario.
 */
fun addMatchToCalendar(
    context: Context,
    rival: String,
    teamName: String,
    startMillis: Long,
    location: String? = null,
    round: Int? = null,
) {
    val base = Intent(Intent.ACTION_INSERT)
        .setData(CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMillis + MATCH_DURATION_MS)
        .putExtra(CalendarContract.Events.TITLE, "⚽ ${rival.trim()}")
        .putExtra(
            CalendarContract.Events.DESCRIPTION,
            "${teamName.trim()} vs ${rival.trim()}" + (round?.let { " · Jornada $it" } ?: ""),
        )
        .apply { if (!location.isNullOrBlank()) putExtra(CalendarContract.Events.EVENT_LOCATION, location) }

    val candidates = listOf(Intent(base).setPackage(GOOGLE_CALENDAR), base)
    for (intent in candidates) {
        if (intent.resolveActivity(context.packageManager) != null) {
            try {
                context.startActivity(intent)
                return
            } catch (_: ActivityNotFoundException) {
                // Prueba la siguiente opción.
            }
        }
    }
    Toast.makeText(context, "No hay ninguna app de calendario", Toast.LENGTH_LONG).show()
}
