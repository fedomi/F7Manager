package com.f7manager.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TeamDao {
    @Query("SELECT * FROM team WHERE id = 1")
    fun observeTeam(): Flow<Team?>

    @Upsert
    suspend fun upsert(team: Team)

    @Query("UPDATE team SET formation = :formation WHERE id = 1")
    suspend fun setFormation(formation: String)

    @Query("UPDATE team SET name = :name WHERE id = 1")
    suspend fun rename(name: String)

    @Query("SELECT crestPath FROM team WHERE id = 1")
    suspend fun crestPath(): String?

    @Query("UPDATE team SET crestPath = :path WHERE id = 1")
    suspend fun setCrestPath(path: String?)

    @Query("UPDATE team SET primaryColor = :primary, playerTextColor = :playerText WHERE id = 1")
    suspend fun setColors(primary: Int, playerText: Int)
}

@Dao
interface PlayerDao {
    @Query(
        "SELECT * FROM players " +
            "ORDER BY CASE WHEN number IS NULL THEN 1 ELSE 0 END, number, name COLLATE NOCASE"
    )
    fun observePlayers(): Flow<List<Player>>

    @Query(
        """
        SELECT p.*,
            (SELECT COALESCE(SUM(mp.goals), 0) FROM match_players mp
                JOIN matches m ON m.id = mp.matchId
                WHERE mp.playerId = p.id AND m.closed = 1) AS goals,
            (SELECT COUNT(*) FROM match_players mp
                JOIN matches m ON m.id = mp.matchId
                WHERE mp.playerId = p.id AND m.closed = 1) AS matchesPlayed
        FROM players p
        ORDER BY CASE WHEN p.number IS NULL THEN 1 ELSE 0 END, p.number, p.name COLLATE NOCASE
        """
    )
    fun observePlayerStats(): Flow<List<PlayerStats>>

    @Insert
    suspend fun insert(player: Player): Long

    @Update
    suspend fun update(player: Player)

    @Delete
    suspend fun delete(player: Player)
}

@Dao
abstract class LineupDao {
    @Query("SELECT * FROM lineup_slots WHERE playerId IS NOT NULL")
    abstract fun observeLineup(): Flow<List<LineupSlot>>

    @Query("SELECT * FROM lineup_slots WHERE slot = :slot")
    abstract suspend fun getSlot(slot: Int): LineupSlot?

    @Query("SELECT slot FROM lineup_slots WHERE playerId = :playerId LIMIT 1")
    abstract suspend fun slotOf(playerId: Long): Int?

    @Upsert
    abstract suspend fun upsert(slot: LineupSlot)

    /**
     * Coloca a un jugador en un puesto. Si ya estaba en otro puesto, intercambia
     * su sitio con el jugador que ocupaba el puesto elegido.
     */
    @Transaction
    open suspend fun assign(slot: Int, playerId: Long?) {
        if (playerId != null) {
            val previousOccupant = getSlot(slot)?.playerId
            val oldSlot = slotOf(playerId)
            if (oldSlot != null && oldSlot != slot) {
                upsert(LineupSlot(oldSlot, previousOccupant))
            }
        }
        upsert(LineupSlot(slot, playerId))
    }
}

@Dao
abstract class MatchDao {
    @Query("SELECT * FROM matches ORDER BY dateMillis DESC, id DESC")
    abstract fun observeMatches(): Flow<List<Match>>

    @Query("SELECT * FROM matches WHERE id = :id")
    abstract fun observeMatch(id: Long): Flow<Match?>

    @Query(
        "SELECT * FROM match_players WHERE matchId = :id " +
            "ORDER BY starter DESC, slot, CASE WHEN playerNumber IS NULL THEN 1 ELSE 0 END, " +
            "playerNumber, playerName COLLATE NOCASE"
    )
    abstract fun observeMatchPlayers(id: Long): Flow<List<MatchPlayer>>

    @Query("SELECT * FROM matches WHERE id = :id")
    abstract suspend fun getMatch(id: Long): Match?

    @Query("SELECT * FROM matches")
    abstract suspend fun getAllMatches(): List<Match>

    @Update
    abstract suspend fun update(match: Match)

    @Query("UPDATE matches SET calendarEventId = :eventId WHERE id = :id")
    abstract suspend fun setCalendarEventId(id: Long, eventId: Long?)

    @Query("SELECT * FROM match_players WHERE matchId = :id")
    abstract suspend fun getMatchPlayers(id: Long): List<MatchPlayer>

    @Insert
    abstract suspend fun insertMatch(match: Match): Long

    @Insert
    abstract suspend fun insertMatchPlayers(players: List<MatchPlayer>)

    @Transaction
    open suspend fun createMatch(match: Match, players: List<MatchPlayer>): Long {
        val id = insertMatch(match)
        insertMatchPlayers(players.map { it.copy(matchId = id) })
        return id
    }

    @Query(
        "UPDATE matches SET rival = :rival, dateMillis = :dateMillis, formation = :formation, " +
            "location = :location WHERE id = :id"
    )
    abstract suspend fun updateMatchInfo(id: Long, rival: String, dateMillis: Long, formation: String, location: String?)

    @Query("DELETE FROM match_players WHERE matchId = :id")
    abstract suspend fun deleteMatchPlayers(id: Long)

    /** Actualiza un partido abierto y sustituye por completo su convocatoria. */
    @Transaction
    open suspend fun updateMatch(
        id: Long,
        rival: String,
        dateMillis: Long,
        formation: String,
        location: String?,
        players: List<MatchPlayer>,
    ) {
        updateMatchInfo(id, rival, dateMillis, formation, location)
        deleteMatchPlayers(id)
        insertMatchPlayers(players.map { it.copy(matchId = id) })
    }

    @Query("UPDATE matches SET closed = 1, goalsFor = :goalsFor, goalsAgainst = :goalsAgainst WHERE id = :id")
    abstract suspend fun setResult(id: Long, goalsFor: Int, goalsAgainst: Int)

    @Query("UPDATE match_players SET goals = 0 WHERE matchId = :id")
    abstract suspend fun resetGoals(id: Long)

    @Query("UPDATE match_players SET goals = :goals WHERE matchId = :id AND playerId = :playerId")
    abstract suspend fun setGoals(id: Long, playerId: Long, goals: Int)

    @Transaction
    open suspend fun closeMatch(id: Long, goalsFor: Int, goalsAgainst: Int, scorers: Map<Long, Int>) {
        setResult(id, goalsFor, goalsAgainst)
        resetGoals(id)
        scorers.filterValues { it > 0 }.forEach { (playerId, goals) -> setGoals(id, playerId, goals) }
    }

    @Query("DELETE FROM matches WHERE id = :id")
    abstract suspend fun deleteMatch(id: Long)
}
