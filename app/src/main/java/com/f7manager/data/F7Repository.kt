package com.f7manager.data

import android.content.Context
import android.net.Uri
import com.f7manager.model.Formations
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class F7Repository(db: AppDatabase, context: Context) {
    private val crests = CrestStore(context.applicationContext)
    private val teamDao = db.teamDao()
    private val playerDao = db.playerDao()
    private val lineupDao = db.lineupDao()
    private val matchDao = db.matchDao()

    val team: Flow<Team?> = teamDao.observeTeam()
    val players: Flow<List<Player>> = playerDao.observePlayers()
    val playerStats: Flow<List<PlayerStats>> = playerDao.observePlayerStats()

    /** Puesto -> id de jugador. */
    val lineup: Flow<Map<Int, Long>> = lineupDao.observeLineup().map { slots ->
        slots.mapNotNull { s -> s.playerId?.let { s.slot to it } }.toMap()
    }

    val matches: Flow<List<Match>> = matchDao.observeMatches()

    fun match(id: Long): Flow<Match?> = matchDao.observeMatch(id)
    fun matchPlayers(id: Long): Flow<List<MatchPlayer>> = matchDao.observeMatchPlayers(id)

    suspend fun createTeam(name: String, crestPath: String?) =
        teamDao.upsert(Team(name = name.trim(), formation = Formations.DEFAULT, crestPath = crestPath))

    suspend fun renameTeam(name: String) = teamDao.rename(name.trim())
    suspend fun setColors(primary: Int, playerText: Int) = teamDao.setColors(primary, playerText)

    /** Guarda una imagen como escudo, sin asignarla todavía al equipo. */
    suspend fun saveCrestImage(uri: Uri): String? = crests.save(uri)
    suspend fun deleteCrestImage(path: String?) = crests.delete(path)

    /** Cambia (o quita, con null) el escudo del equipo y borra el archivo anterior. */
    suspend fun setCrest(path: String?) {
        val old = teamDao.crestPath()
        teamDao.setCrestPath(path)
        if (old != null && old != path) crests.delete(old)
    }
    suspend fun setFormation(name: String) = teamDao.setFormation(name)

    suspend fun addPlayer(name: String, number: Int?, position: PlayerPosition): Long =
        playerDao.insert(Player(name = name.trim(), number = number, position = position))

    suspend fun updatePlayer(player: Player) = playerDao.update(player.copy(name = player.name.trim()))
    suspend fun deletePlayer(player: Player) = playerDao.delete(player)

    suspend fun assignSlot(slot: Int, playerId: Long?) = lineupDao.assign(slot, playerId)

    suspend fun createMatch(
        rival: String,
        dateMillis: Long,
        formation: String,
        calledIds: List<Long>,
        starters: Map<Int, Long>,
        allPlayers: List<Player>,
    ): Long = matchDao.createMatch(
        Match(rival = rival.trim(), dateMillis = dateMillis, formation = formation),
        buildMatchPlayers(calledIds, starters, allPlayers),
    )

    suspend fun getMatch(id: Long): Match? = matchDao.getMatch(id)
    suspend fun getMatchPlayers(id: Long): List<MatchPlayer> = matchDao.getMatchPlayers(id)

    /** Edita un partido abierto: datos, convocados y titulares. */
    suspend fun updateMatch(
        id: Long,
        rival: String,
        dateMillis: Long,
        formation: String,
        calledIds: List<Long>,
        starters: Map<Int, Long>,
        allPlayers: List<Player>,
    ) = matchDao.updateMatch(
        id, rival.trim(), dateMillis, formation,
        buildMatchPlayers(calledIds, starters, allPlayers),
    )

    private fun buildMatchPlayers(
        calledIds: List<Long>,
        starters: Map<Int, Long>,
        allPlayers: List<Player>,
    ): List<MatchPlayer> {
        val byId = allPlayers.associateBy { it.id }
        val slotOfPlayer = starters.entries.associate { (slot, playerId) -> playerId to slot }
        return calledIds.mapNotNull { byId[it] }.map { p ->
            MatchPlayer(
                matchId = 0,
                playerId = p.id,
                playerName = p.name,
                playerNumber = p.number,
                starter = slotOfPlayer.containsKey(p.id),
                slot = slotOfPlayer[p.id],
            )
        }
    }

    suspend fun closeMatch(id: Long, goalsFor: Int, goalsAgainst: Int, scorers: Map<Long, Int>) =
        matchDao.closeMatch(id, goalsFor, goalsAgainst, scorers)

    suspend fun deleteMatch(id: Long) = matchDao.deleteMatch(id)
}
