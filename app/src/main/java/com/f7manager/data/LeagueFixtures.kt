package com.f7manager.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Un partido del calendario de la liga, ya visto desde nuestro equipo. */
data class Fixture(
    val round: Int,
    val startMillis: Long,
    val rival: String,
    val home: Boolean,
    val venue: String?,
    /** Goles a favor y en contra si ya se jugó. */
    val goalsFor: Int?,
    val goalsAgainst: Int?,
    val key: String,
) {
    val played: Boolean get() = goalsFor != null && goalsAgainst != null
}

data class LeagueFixtures(
    val league: String,
    val group: String,
    val team: String,
    val updated: String?,
    val fixtures: List<Fixture>,
)

/** Normaliza nombres de equipo: sin tildes, sin signos, en minúsculas. "C.D.E. Vascón" -> "cde vascon". */
fun normalizeTeamName(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase()
        .replace(Regex("[^a-z0-9 ]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()

/** Dos nombres de equipo son el mismo si uno contiene al otro (normalizados). */
fun sameTeam(a: String, b: String): Boolean {
    val x = normalizeTeamName(a)
    val y = normalizeTeamName(b)
    if (x.isEmpty() || y.isEmpty()) return false
    return x == y || (x.length >= 3 && y.length >= 3 && (x.contains(y) || y.contains(x)))
}

/** Lee el calendario de la liga: el último JSON importado (filesDir) o el que trae la app. */
class LeagueFixturesStore(context: Context) {
    private val context = context.applicationContext
    private val localFile get() = File(context.filesDir, FILE_NAME)

    suspend fun load(): LeagueFixtures = withContext(Dispatchers.IO) {
        val local = localFile
        if (local.exists()) runCatching { parse(local.readText()) }.getOrNull()?.let { return@withContext it }
        parse(context.assets.open(FILE_NAME).bufferedReader().use { it.readText() })
    }

    /** Importa un JSON elegido por el usuario. Lanza una excepción si no es válido. */
    suspend fun import(uri: Uri): LeagueFixtures = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: error("No se pudo leer el archivo")
        val parsed = parse(text)
        localFile.writeText(text)
        parsed
    }

    companion object {
        const val FILE_NAME = "partidos_liga.json"

        fun parse(text: String): LeagueFixtures {
            val root = JSONObject(text.trimStart('﻿'))
            val team = root.getString("equipo")
            val league = root.optString("liga")
            val group = root.optString("grupo")
            val zone = runCatching { ZoneId.of(root.optString("zona_horaria", "Europe/Madrid")) }
                .getOrDefault(ZoneId.of("Europe/Madrid"))
            val arr = root.getJSONArray("partidos")
            val fixtures = (0 until arr.length()).map { i ->
                val p = arr.getJSONObject(i)
                val round = p.optInt("jornada", i + 1)
                val local = p.getString("local")
                val visitor = p.getString("visitante")
                val home = sameTeam(local, team)
                require(home || sameTeam(visitor, team)) { "La jornada $round no es de $team" }
                val date = LocalDate.parse(p.getString("fecha").take(10))
                val time = p.optString("hora").takeIf { it.length >= 4 }?.let { LocalTime.parse(it.padStart(5, '0')) }
                    ?: LocalTime.of(21, 0)
                val start = date.atTime(time).atZone(zone).toInstant().toEpochMilli()
                val gl = if (p.isNull("goles_local")) null else p.optInt("goles_local")
                val gv = if (p.isNull("goles_visitante")) null else p.optInt("goles_visitante")
                Fixture(
                    round = round,
                    startMillis = start,
                    rival = if (home) visitor else local,
                    home = home,
                    venue = p.optString("instalacion").ifBlank { null },
                    goalsFor = if (home) gl else gv,
                    goalsAgainst = if (home) gv else gl,
                    key = "liga:${normalizeTeamName(league)}:${normalizeTeamName(group)}:J$round",
                )
            }.sortedBy { it.round }
            require(fixtures.isNotEmpty()) { "El archivo no tiene partidos" }
            return LeagueFixtures(league, group, team, root.optString("fecha_consulta").ifBlank { null }, fixtures)
        }

        /** Mismo día en la zona de Madrid. */
        fun sameDay(a: Long, b: Long): Boolean {
            val zone = ZoneId.of("Europe/Madrid")
            return Instant.ofEpochMilli(a).atZone(zone).toLocalDate() == Instant.ofEpochMilli(b).atZone(zone).toLocalDate()
        }
    }
}
