package com.f7manager.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

data class StandingRow(
    val position: Int,
    val team: String,
    val points: Int,
    val played: Int,
    val won: Int,
    val drawn: Int,
    val lost: Int,
    val goalsFor: Int,
    val goalsAgainst: Int,
    val goalDifference: Int,
    /** Últimos resultados: "V", "E" o "D". */
    val lastResults: List<String>,
)

data class StandingsGroup(val name: String, val rows: List<StandingRow>)

data class Standings(
    val league: String,
    val tournament: String,
    val source: String?,
    /** Fecha de consulta tal como viene en el archivo (AAAA-MM-DD). */
    val updated: String?,
    val groups: List<StandingsGroup>,
)

/**
 * Clasificación de la liga. Usa el último JSON importado por el usuario (filesDir) y,
 * si no hay, el que viene dentro de la app (assets/clasificacion.json).
 */
class StandingsStore(context: Context) {
    private val context = context.applicationContext
    private val localFile get() = File(context.filesDir, FILE_NAME)

    suspend fun load(): Standings = withContext(Dispatchers.IO) {
        val local = localFile
        if (local.exists()) {
            runCatching { parse(local.readText()) }.getOrNull()?.let { return@withContext it }
        }
        parse(context.assets.open(FILE_NAME).bufferedReader().use { it.readText() })
    }

    /** Guarda un JSON ya validado como clasificación actual. */
    suspend fun save(text: String): Standings = withContext(Dispatchers.IO) {
        val standings = parse(text)
        localFile.writeText(text)
        standings
    }

    /** Importa un JSON elegido por el usuario. Lanza una excepción si el archivo no es válido. */
    suspend fun import(uri: Uri): Standings = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: error("No se pudo leer el archivo")
        val standings = parse(text)
        localFile.writeText(text)
        standings
    }

    companion object {
        const val FILE_NAME = "clasificacion.json"

        fun parse(text: String): Standings {
            val root = JSONObject(text.trimStart('\uFEFF'))
            val groupsJson = root.getJSONArray("grupos")
            val groups = (0 until groupsJson.length()).map { i ->
                val g = groupsJson.getJSONObject(i)
                val rowsJson = g.getJSONArray("clasificacion")
                StandingsGroup(
                    name = g.getString("grupo"),
                    rows = (0 until rowsJson.length()).map { j ->
                        val r = rowsJson.getJSONObject(j)
                        val gf = r.optInt("goles_favor")
                        val gc = r.optInt("goles_contra")
                        val last = r.optJSONArray("ultimos_resultados")
                        StandingRow(
                            position = r.optInt("posicion", j + 1),
                            team = r.getString("equipo"),
                            points = r.optInt("puntos"),
                            played = r.optInt("jugados"),
                            won = r.optInt("ganados"),
                            drawn = r.optInt("empatados"),
                            lost = r.optInt("perdidos"),
                            goalsFor = gf,
                            goalsAgainst = gc,
                            goalDifference = r.optInt("diferencia_goles", gf - gc),
                            lastResults = if (last == null) emptyList()
                            else (0 until last.length()).map { k -> last.getString(k).trim().uppercase() },
                        )
                    }.sortedBy { it.position },
                )
            }
            require(groups.isNotEmpty()) { "El archivo no tiene grupos" }
            return Standings(
                league = root.optString("liga"),
                tournament = root.optString("torneo"),
                source = root.optString("fuente").ifBlank { null },
                updated = root.optString("fecha_consulta").ifBlank { null },
                groups = groups,
            )
        }
    }
}
