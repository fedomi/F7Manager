package com.f7manager.data

import android.content.Context
import android.net.Uri
import com.f7manager.model.Formations
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class F7Repository(db: AppDatabase, context: Context) {
    private val crests = CrestStore(context.applicationContext)
    val calendar = CalendarSync(context.applicationContext)
    val leagueFixtures = LeagueFixturesStore(context.applicationContext)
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
        location: String? = null,
    ): Long = matchDao.createMatch(
        Match(rival = rival.trim(), dateMillis = dateMillis, formation = formation, location = location?.trim()?.ifBlank { null }),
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
        location: String?,
    ) {
        matchDao.updateMatch(
            id, rival.trim(), dateMillis, formation, location?.trim()?.ifBlank { null },
            buildMatchPlayers(calledIds, starters, allPlayers),
        )
        // Si el partido ya tenía evento en el calendario, se actualiza también.
        val match = matchDao.getMatch(id) ?: return
        val teamName = teamDao.observeTeam().first()?.name ?: ""
        calendar.updateIfExists(match, teamName)
    }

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

    /** Borra el partido y, si se pide, su evento del calendario. */
    suspend fun deleteMatch(id: Long, deleteEvent: Boolean = false) {
        if (deleteEvent) matchDao.getMatch(id)?.calendarEventId?.let { calendar.delete(it) }
        matchDao.deleteMatch(id)
    }

    // ---- Partidos de la liga ----

    /** Calcula qué pasará con cada partido de la liga al importarlo, sin guardar nada. */
    suspend fun planLeagueImport(fixtures: List<Fixture>): List<ImportPlan> {
        val existing = matchDao.getAllMatches()
        val linked = mutableSetOf<Long>()
        return fixtures.map { f ->
            val byKey = existing.firstOrNull { it.leagueKey == f.key }
            if (byKey != null) {
                linked += byKey.id
                val updated = applyFixture(byKey, f)
                ImportPlan(f, if (updated == byKey) ImportAction.UNCHANGED else ImportAction.UPDATE, byKey.id)
            } else {
                val sameDay = existing.firstOrNull {
                    it.leagueKey == null && it.id !in linked &&
                        LeagueFixturesStore.sameDay(it.dateMillis, f.startMillis) && sameTeam(it.rival, f.rival)
                }
                if (sameDay != null) {
                    linked += sameDay.id
                    ImportPlan(f, ImportAction.LINK, sameDay.id)
                } else {
                    ImportPlan(f, ImportAction.CREATE, null)
                }
            }
        }
    }

    /** Importa los partidos de la liga. Nunca toca convocados ni goleadores de los partidos existentes. */
    suspend fun importLeague(fixtures: List<Fixture>): ImportPlan.Summary {
        val formation = teamDao.observeTeam().first()?.formation ?: Formations.DEFAULT
        val plan = planLeagueImport(fixtures)
        plan.forEach { p ->
            when (p.action) {
                ImportAction.CREATE -> matchDao.insertMatch(
                    Match(
                        rival = p.fixture.rival.trim(),
                        dateMillis = p.fixture.startMillis,
                        formation = formation,
                        closed = p.fixture.played,
                        goalsFor = p.fixture.goalsFor,
                        goalsAgainst = p.fixture.goalsAgainst,
                        location = p.fixture.venue,
                        round = p.fixture.round,
                        home = p.fixture.home,
                        leagueKey = p.fixture.key,
                    )
                )
                ImportAction.UPDATE, ImportAction.LINK -> {
                    val current = matchDao.getMatch(p.matchId!!) ?: return@forEach
                    matchDao.update(applyFixture(current, p.fixture))
                }
                ImportAction.UNCHANGED -> Unit
            }
        }
        return ImportPlan.summarize(plan)
    }

    /** Copia al partido los datos de la liga: fecha, hora, jornada, instalación y, si ya se jugó, el resultado. */
    private fun applyFixture(match: Match, f: Fixture): Match {
        var m = match.copy(
            dateMillis = f.startMillis,
            location = f.venue ?: match.location,
            round = f.round,
            home = f.home,
            leagueKey = f.key,
        )
        if (f.played && !match.closed) m = m.copy(closed = true, goalsFor = f.goalsFor, goalsAgainst = f.goalsAgainst)
        return m
    }

    /** Crea o actualiza en el calendario los eventos de los partidos pendientes y futuros. */
    suspend fun syncPendingToCalendar(calendarId: Long): Pair<Int, Int> {
        val teamName = teamDao.observeTeam().first()?.name ?: ""
        val now = System.currentTimeMillis()
        var created = 0
        var updated = 0
        matchDao.getAllMatches().filter { !it.closed && it.dateMillis > now }.forEach { m ->
            val (eventId, isNew) = calendar.upsert(m, teamName, calendarId) ?: return@forEach
            if (eventId != m.calendarEventId) matchDao.setCalendarEventId(m.id, eventId)
            if (isNew) created++ else updated++
        }
        calendar.preferredCalendarId = calendarId
        return created to updated
    }
}

enum class ImportAction { CREATE, LINK, UPDATE, UNCHANGED }

/** Qué se hará con un partido de la liga al importarlo. */
data class ImportPlan(val fixture: Fixture, val action: ImportAction, val matchId: Long?) {
    data class Summary(val created: Int, val linked: Int, val updated: Int, val unchanged: Int)

    companion object {
        fun summarize(plan: List<ImportPlan>) = Summary(
            created = plan.count { it.action == ImportAction.CREATE },
            linked = plan.count { it.action == ImportAction.LINK },
            updated = plan.count { it.action == ImportAction.UPDATE },
            unchanged = plan.count { it.action == ImportAction.UNCHANGED },
        )
    }
}
