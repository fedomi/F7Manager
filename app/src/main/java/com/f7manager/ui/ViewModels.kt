package com.f7manager.ui

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.f7manager.F7App
import com.f7manager.data.F7Repository
import com.f7manager.data.ImportPlan
import com.f7manager.data.LeagueFixtures
import com.f7manager.data.Match
import com.f7manager.data.MatchPlayer
import com.f7manager.data.Player
import com.f7manager.data.PlayerPosition
import com.f7manager.data.PlayerStats
import com.f7manager.data.Standings
import com.f7manager.data.StandingsStore
import com.f7manager.data.StandingsSource
import com.f7manager.data.StandingsUpdater
import com.f7manager.data.Team
import com.f7manager.model.Formations
import com.f7manager.ui.components.todayAt
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private fun CreationExtras.repository(): F7Repository = (this[APPLICATION_KEY] as F7App).repository

sealed interface TeamState {
    data object Loading : TeamState
    data class Loaded(val team: Team?) : TeamState
}

/** ViewModel compartido por las pantallas principales (equipo, jugadores, partidos). */
class AppViewModel(private val repo: F7Repository) : ViewModel() {

    val team: StateFlow<TeamState> = repo.team
        .map<Team?, TeamState> { TeamState.Loaded(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TeamState.Loading)

    val players: StateFlow<List<Player>> = repo.players
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playerStats: StateFlow<List<PlayerStats>> = repo.playerStats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val lineup: StateFlow<Map<Int, Long>> = repo.lineup
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val matches: StateFlow<List<Match>> = repo.matches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Escudo elegido durante la creación del equipo (aún sin equipo en la base de datos). */
    var setupCrestPath by mutableStateOf<String?>(null)
        private set

    /** true mientras se procesa una imagen de escudo. */
    var crestBusy by mutableStateOf(false)
        private set

    fun pickSetupCrest(uri: Uri) = viewModelScope.launch {
        crestBusy = true
        val path = repo.saveCrestImage(uri)
        if (path != null) {
            repo.deleteCrestImage(setupCrestPath)
            setupCrestPath = path
        }
        crestBusy = false
    }

    fun removeSetupCrest() = viewModelScope.launch {
        repo.deleteCrestImage(setupCrestPath)
        setupCrestPath = null
    }

    fun createTeam(name: String) = viewModelScope.launch {
        repo.createTeam(name, setupCrestPath)
        setupCrestPath = null
    }

    fun renameTeam(name: String) = viewModelScope.launch { repo.renameTeam(name) }

    fun saveTeamSettings(name: String, primaryColor: Int, playerTextColor: Int) = viewModelScope.launch {
        repo.renameTeam(name)
        repo.setColors(primaryColor, playerTextColor)
    }

    fun changeCrest(uri: Uri) = viewModelScope.launch {
        crestBusy = true
        repo.saveCrestImage(uri)?.let { repo.setCrest(it) }
        crestBusy = false
    }

    fun removeCrest() = viewModelScope.launch { repo.setCrest(null) }

    /** Acceso al calendario del móvil (permisos y calendarios). */
    val calendar get() = repo.calendar

    /** Crea o actualiza los eventos de los partidos pendientes. Devuelve (creados, actualizados). */
    suspend fun syncPendingToCalendar(calendarId: Long): Pair<Int, Int> = repo.syncPendingToCalendar(calendarId)
    fun setFormation(name: String) = viewModelScope.launch { repo.setFormation(name) }
    fun assignSlot(slot: Int, playerId: Long?) = viewModelScope.launch { repo.assignSlot(slot, playerId) }

    fun addPlayer(name: String, number: Int?, position: PlayerPosition) =
        viewModelScope.launch { repo.addPlayer(name, number, position) }

    fun updatePlayer(player: Player) = viewModelScope.launch { repo.updatePlayer(player) }
    fun deletePlayer(player: Player) = viewModelScope.launch { repo.deletePlayer(player) }

    companion object {
        val Factory = viewModelFactory {
            initializer { AppViewModel(repository()) }
        }
    }
}

/**
 * Estado del asistente para crear un partido: primero convocados, después titulares.
 * Si la ruta trae un matchId, edita ese partido (abierto) en lugar de crear uno nuevo.
 */
class NewMatchViewModel(
    private val repo: F7Repository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    /** Id del partido que se edita, o null si es un partido nuevo. */
    val editingMatchId: Long? = savedStateHandle.get<Long>("matchId")
    val isEditing: Boolean get() = editingMatchId != null

    var loaded by mutableStateOf(false)
        private set
    var step by mutableIntStateOf(0)
    var rival by mutableStateOf("")
    var location by mutableStateOf("")
    /** Día y hora del partido (instante en milisegundos). Por defecto, hoy a las 21:00. */
    var dateMillis by mutableLongStateOf(todayAt(21))

    /** Abrir Google Calendar para crear el evento al guardar. */
    var addToCalendar by mutableStateOf(editingMatchId == null)
    var formationName by mutableStateOf(Formations.DEFAULT)
    var players by mutableStateOf<List<Player>>(emptyList())
        private set

    /** Ids de los convocados. */
    val called = mutableStateListOf<Long>()

    /** Puesto -> id del titular. */
    val starters = mutableStateMapOf<Int, Long>()

    var saving by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            val all = repo.players.first()
            players = all
            val ids = all.map { it.id }.toSet()
            val editId = editingMatchId
            val match = editId?.let { repo.getMatch(it) }
            if (editId != null && match != null) {
                // Partido existente: los jugadores borrados desde entonces se quedan fuera.
                val saved = repo.getMatchPlayers(editId).filter { it.playerId in ids }
                rival = match.rival
                location = match.location ?: ""
                dateMillis = match.dateMillis
                formationName = match.formation
                val savedIds = saved.map { it.playerId }.toSet()
                called.addAll(all.map { it.id }.filter { it in savedIds })
                saved.forEach { mp -> if (mp.starter && mp.slot != null) starters[mp.slot] = mp.playerId }
            } else {
                val lineup = repo.lineup.first()
                val team = repo.team.first()
                called.addAll(all.map { it.id })
                formationName = team?.formation ?: Formations.DEFAULT
                starters.putAll(lineup.filterValues { it in ids })
            }
            loaded = true
        }
    }

    fun toggleCalled(playerId: Long) {
        if (playerId in called) {
            called.remove(playerId)
            starters.entries.firstOrNull { it.value == playerId }?.let { starters.remove(it.key) }
        } else {
            called.add(playerId)
        }
    }

    fun setAllCalled(all: Boolean) {
        called.clear()
        if (all) called.addAll(players.map { it.id }) else starters.clear()
    }

    fun assign(slot: Int, playerId: Long?) {
        if (playerId == null) {
            starters.remove(slot)
            return
        }
        val previous = starters[slot]
        val oldSlot = starters.entries.firstOrNull { it.value == playerId }?.key
        if (oldSlot != null && oldSlot != slot) {
            if (previous != null) starters[oldSlot] = previous else starters.remove(oldSlot)
        }
        starters[slot] = playerId
    }

    fun save(onSaved: (Long) -> Unit) {
        if (saving) return
        saving = true
        viewModelScope.launch {
            // Solo se guardan los puestos que existen en la formación elegida.
            val slotCount = Formations.byName(formationName).slots.size
            val validStarters = starters.filterKeys { it < slotCount }
            val editId = editingMatchId
            val id = if (editId != null) {
                repo.updateMatch(
                    id = editId,
                    rival = rival,
                    dateMillis = dateMillis,
                    formation = formationName,
                    calledIds = called.toList(),
                    starters = validStarters,
                    allPlayers = players,
                    location = location,
                )
                editId
            } else {
                repo.createMatch(
                    rival = rival,
                    dateMillis = dateMillis,
                    formation = formationName,
                    calledIds = called.toList(),
                    starters = validStarters,
                    allPlayers = players,
                    location = location,
                )
            }
            onSaved(id)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { NewMatchViewModel(repository(), createSavedStateHandle()) }
        }
    }
}

/** Detalle de un partido y formulario para cerrarlo con resultado y goleadores. */
class MatchDetailViewModel(
    private val repo: F7Repository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    val matchId: Long = checkNotNull(savedStateHandle.get<Long>("matchId"))

    val match: StateFlow<Match?> = repo.match(matchId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val players: StateFlow<List<MatchPlayer>> = repo.matchPlayers(matchId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    var editing by mutableStateOf(false)
        private set
    var goalsFor by mutableIntStateOf(0)
    var goalsAgainst by mutableIntStateOf(0)
    val scorers = mutableStateMapOf<Long, Int>()

    val assignedGoals: Int get() = scorers.values.sum()

    fun startEditing() {
        val m = match.value ?: return
        goalsFor = m.goalsFor ?: 0
        goalsAgainst = m.goalsAgainst ?: 0
        scorers.clear()
        players.value.filter { it.goals > 0 }.forEach { scorers[it.playerId] = it.goals }
        editing = true
    }

    fun cancelEditing() {
        editing = false
    }

    fun changeScorer(playerId: Long, delta: Int) {
        val value = ((scorers[playerId] ?: 0) + delta).coerceAtLeast(0)
        if (delta > 0 && assignedGoals >= goalsFor) goalsFor = assignedGoals + 1
        scorers[playerId] = value
    }

    fun saveResult() {
        viewModelScope.launch {
            repo.closeMatch(matchId, goalsFor, goalsAgainst, scorers.toMap())
            editing = false
        }
    }

    /** Si el partido tiene evento en el calendario y hay permiso para borrarlo. */
    val canDeleteEvent: Boolean get() = match.value?.calendarEventId != null && repo.calendar.hasPermission

    fun delete(deleteEvent: Boolean, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repo.deleteMatch(matchId, deleteEvent)
            onDeleted()
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { MatchDetailViewModel(repository(), createSavedStateHandle()) }
        }
    }
}

/** Clasificación de la liga, cargada del JSON. */
class StandingsViewModel(private val store: StandingsStore) : ViewModel() {
    var standings by mutableStateOf<Standings?>(null)
        private set
    var loadError by mutableStateOf<String?>(null)
        private set
    /** true mientras se actualiza desde internet. */
    var updating by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            runCatching { store.load() }
                .onSuccess { standings = it }
                .onFailure { loadError = "No se pudo cargar la clasificación" }
            // Si los datos son de antes del último martes a las 13:00, intenta traer los de GitHub sin molestar.
            if (StandingsUpdater.isStale(standings?.updated)) {
                StandingsUpdater.fromGitHub()?.let { text ->
                    val remote = runCatching { StandingsStore.parse(text) }.getOrNull()
                    if (remote != null && isNewer(remote)) {
                        runCatching { store.save(text) }.onSuccess { standings = it }
                    }
                }
            }
        }
    }

    private fun isNewer(s: Standings): Boolean = (s.updated ?: "") >= (standings?.updated ?: "")

    /** Actualización manual: primero la web, después GitHub. */
    fun update(context: Context, onResult: (String) -> Unit) {
        if (updating) return
        updating = true
        viewModelScope.launch {
            var source: StandingsSource? = null
            var text = StandingsUpdater.fromWeb(context, standings)
            if (text != null) source = StandingsSource.WEB else {
                text = StandingsUpdater.fromGitHub()
                if (text != null) source = StandingsSource.GITHUB
            }
            val saved = text?.let { t -> runCatching { store.save(t) }.getOrNull() }
            if (saved != null && source != null) {
                standings = saved
                loadError = null
                onResult("Clasificación actualizada (${source.label})")
            } else {
                val date = standings?.updated?.let { formatIsoDay(it) } ?: "antes"
                onResult("No se ha podido actualizar. Se mantienen los datos del $date")
            }
            updating = false
        }
    }

    /** Importa un JSON nuevo. Devuelve el mensaje a mostrar al usuario. */
    fun import(uri: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { store.import(uri) }
                .onSuccess {
                    standings = it
                    loadError = null
                    onResult("Clasificación actualizada")
                }
                .onFailure { onResult("El archivo no es una clasificación válida") }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { StandingsViewModel(StandingsStore(this[APPLICATION_KEY] as F7App)) }
        }
    }
}

/** Importación de los partidos de la liga. */
class LeagueImportViewModel(private val repo: F7Repository) : ViewModel() {
    var fixtures by mutableStateOf<LeagueFixtures?>(null)
        private set
    var plan by mutableStateOf<List<ImportPlan>>(emptyList())
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    /** Resumen de la última importación hecha. */
    var imported by mutableStateOf<ImportPlan.Summary?>(null)
        private set

    init {
        viewModelScope.launch {
            runCatching { repo.leagueFixtures.load() }
                .onSuccess { setFixtures(it) }
                .onFailure { error = "No se pudieron cargar los partidos de la liga" }
        }
    }

    private suspend fun setFixtures(f: LeagueFixtures) {
        fixtures = f
        plan = repo.planLeagueImport(f.fixtures)
        error = null
    }

    fun loadFile(uri: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { repo.leagueFixtures.import(uri) }
                .onSuccess {
                    setFixtures(it)
                    imported = null
                    onResult("Archivo cargado: ${it.fixtures.size} partidos")
                }
                .onFailure { onResult("El archivo no es un calendario de partidos válido") }
        }
    }

    fun import(onDone: (ImportPlan.Summary) -> Unit) {
        val f = fixtures ?: return
        if (busy) return
        busy = true
        viewModelScope.launch {
            val summary = repo.importLeague(f.fixtures)
            plan = repo.planLeagueImport(f.fixtures)
            imported = summary
            busy = false
            onDone(summary)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { LeagueImportViewModel(repository()) }
        }
    }
}

/** "2026-12-14" -> "14/12/2026" */
fun formatIsoDay(iso: String): String {
    val parts = iso.take(10).split("-")
    return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else iso
}
