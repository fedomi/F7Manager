package com.f7manager.data

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.TimeZone

data class DeviceCalendar(
    val id: Long,
    val name: String,
    val account: String,
    val isGoogle: Boolean,
    val isPrimary: Boolean,
)

/** Crea, actualiza y borra eventos de partidos directamente en un calendario del móvil. */
class CalendarSync(context: Context) {
    private val context = context.applicationContext
    private val prefs = context.getSharedPreferences("calendar", Context.MODE_PRIVATE)

    val hasPermission: Boolean
        get() = PERMISSIONS.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    /** Último calendario elegido por el usuario. */
    var preferredCalendarId: Long?
        get() = prefs.getLong("calendarId", -1L).takeIf { it >= 0 }
        set(value) = prefs.edit().putLong("calendarId", value ?: -1L).apply()

    /** Calendarios en los que se puede escribir. */
    suspend fun writableCalendars(): List<DeviceCalendar> = withContext(Dispatchers.IO) {
        if (!hasPermission) return@withContext emptyList()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.IS_PRIMARY,
        )
        val result = mutableListOf<DeviceCalendar>()
        context.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            projection,
            "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ? AND ${CalendarContract.Calendars.VISIBLE} = 1",
            arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString()),
            null,
        )?.use { c ->
            while (c.moveToNext()) {
                result += DeviceCalendar(
                    id = c.getLong(0),
                    name = c.getString(1) ?: "Calendario",
                    account = c.getString(2) ?: "",
                    isGoogle = c.getString(3) == "com.google",
                    isPrimary = c.getInt(4) == 1,
                )
            }
        }
        result.sortedWith(compareByDescending<DeviceCalendar> { it.isGoogle && it.isPrimary }.thenByDescending { it.isGoogle })
    }

    private fun values(match: Match, teamName: String, calendarId: Long?): ContentValues = ContentValues().apply {
        calendarId?.let { put(CalendarContract.Events.CALENDAR_ID, it) }
        put(CalendarContract.Events.TITLE, "⚽ ${match.rival.trim()}")
        put(CalendarContract.Events.DTSTART, match.dateMillis)
        put(CalendarContract.Events.DTEND, match.dateMillis + DURATION_MS)
        put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
        put(CalendarContract.Events.EVENT_LOCATION, match.location ?: "")
        put(CalendarContract.Events.DESCRIPTION, describe(match, teamName))
    }

    /** Si el evento sigue existiendo en el calendario. */
    private fun exists(eventId: Long): Boolean =
        context.contentResolver.query(
            ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId),
            arrayOf(CalendarContract.Events._ID, CalendarContract.Events.DELETED),
            null, null, null,
        )?.use { c -> c.moveToFirst() && c.getInt(1) == 0 } ?: false

    /**
     * Crea o actualiza el evento del partido. Devuelve el id del evento y si es nuevo,
     * o null si no hay permiso o falla.
     */
    suspend fun upsert(match: Match, teamName: String, calendarId: Long): Pair<Long, Boolean>? = withContext(Dispatchers.IO) {
        if (!hasPermission) return@withContext null
        runCatching {
            val existing = match.calendarEventId?.takeIf { exists(it) }
            if (existing != null) {
                context.contentResolver.update(
                    ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existing),
                    values(match, teamName, null), null, null,
                )
                existing to false
            } else {
                val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values(match, teamName, calendarId))
                uri?.let { ContentUris.parseId(it) to true }
            }
        }.getOrNull()
    }

    /** Actualiza el evento de un partido si ya existe. */
    suspend fun updateIfExists(match: Match, teamName: String) = withContext(Dispatchers.IO) {
        val eventId = match.calendarEventId ?: return@withContext
        if (!hasPermission) return@withContext
        runCatching {
            if (exists(eventId)) {
                context.contentResolver.update(
                    ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId),
                    values(match, teamName, null), null, null,
                )
            }
        }
    }

    suspend fun delete(eventId: Long) = withContext(Dispatchers.IO) {
        if (!hasPermission) return@withContext
        runCatching {
            context.contentResolver.delete(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId), null, null)
        }
    }

    companion object {
        val PERMISSIONS = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
        const val DURATION_MS = 60 * 60 * 1000L

        fun describe(match: Match, teamName: String): String =
            "${teamName.trim()} vs ${match.rival.trim()}" + (match.round?.let { " · Jornada $it" } ?: "")
    }
}
