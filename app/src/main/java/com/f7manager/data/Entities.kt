package com.f7manager.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class PlayerPosition(val label: String, val short: String) {
    PORTERO("Portero", "POR"),
    DEFENSA("Defensa", "DEF"),
    MEDIO("Centrocampista", "MED"),
    DELANTERO("Delantero", "DEL"),
}

/** Color principal por defecto (verde), en ARGB. */
const val DEFAULT_PRIMARY_COLOR: Int = -14975173 // 0xFF1B7F3B

/** Color por defecto del texto de los jugadores en el campo (blanco). */
const val DEFAULT_PLAYER_TEXT_COLOR: Int = -1 // 0xFFFFFFFF

/** Solo hay un equipo, siempre con id = 1. */
@Entity(tableName = "team")
data class Team(
    @PrimaryKey val id: Int = 1,
    val name: String,
    val formation: String,
    /** Ruta absoluta del PNG del escudo dentro de filesDir, o null si no hay. */
    val crestPath: String? = null,
    @ColumnInfo(defaultValue = "-14975173")
    val primaryColor: Int = DEFAULT_PRIMARY_COLOR,
    @ColumnInfo(defaultValue = "-1")
    val playerTextColor: Int = DEFAULT_PLAYER_TEXT_COLOR,
)

@Entity(tableName = "players")
data class Player(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val number: Int?,
    val position: PlayerPosition,
)

/** Alineación actual del equipo: qué jugador ocupa cada puesto (0 = portero, 1..6 = resto). */
@Entity(
    tableName = "lineup_slots",
    foreignKeys = [
        ForeignKey(
            entity = Player::class,
            parentColumns = ["id"],
            childColumns = ["playerId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("playerId")],
)
data class LineupSlot(
    @PrimaryKey val slot: Int,
    val playerId: Long?,
)

@Entity(tableName = "matches")
data class Match(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rival: String,
    val dateMillis: Long,
    val formation: String,
    val closed: Boolean = false,
    val goalsFor: Int? = null,
    val goalsAgainst: Int? = null,
    /** Instalación / campo donde se juega. */
    val location: String? = null,
    /** Jornada de la liga, si viene de la liga. */
    val round: Int? = null,
    /** true = jugamos de local, false = de visitante, null = no se sabe. */
    val home: Boolean? = null,
    /** Identificador del partido en la liga (para no importarlo dos veces). */
    val leagueKey: String? = null,
    /** Id del evento creado en el calendario del móvil. */
    val calendarEventId: Long? = null,
)

/**
 * Jugador convocado a un partido. Se guarda una copia del nombre y dorsal para que
 * el historial se mantenga aunque el jugador se borre o cambie después.
 */
@Entity(
    tableName = "match_players",
    primaryKeys = ["matchId", "playerId"],
    foreignKeys = [
        ForeignKey(
            entity = Match::class,
            parentColumns = ["id"],
            childColumns = ["matchId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("matchId"), Index("playerId")],
)
data class MatchPlayer(
    val matchId: Long,
    val playerId: Long,
    val playerName: String,
    val playerNumber: Int?,
    val starter: Boolean,
    val slot: Int?,
    val goals: Int = 0,
)

data class PlayerStats(
    @Embedded val player: Player,
    val goals: Int,
    val matchesPlayed: Int,
)
