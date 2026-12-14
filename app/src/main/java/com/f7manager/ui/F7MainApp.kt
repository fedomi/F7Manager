package com.f7manager.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.f7manager.data.Team
import com.f7manager.ui.screens.CustomizeTeamScreen
import com.f7manager.ui.screens.LeagueImportScreen
import com.f7manager.ui.screens.LineupScreen
import com.f7manager.ui.screens.MatchDetailScreen
import com.f7manager.ui.screens.MatchesScreen
import com.f7manager.ui.screens.NewMatchScreen
import com.f7manager.ui.screens.PlayersScreen
import com.f7manager.ui.screens.StandingsScreen

private object Routes {
    const val LINEUP = "lineup"
    const val PLAYERS = "players"
    const val MATCHES = "matches"
    const val STANDINGS = "standings"
    const val NEW_MATCH = "match/new"
    const val MATCH_DETAIL = "match/{matchId}"
    const val EDIT_MATCH = "match/{matchId}/edit"
    const val CUSTOMIZE = "team/customize"
    const val LEAGUE_IMPORT = "league/import"
    fun matchDetail(id: Long) = "match/$id"
    fun editMatch(id: Long) = "match/$id/edit"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.LINEUP, "Equipo", Icons.Default.Home),
    Tab(Routes.PLAYERS, "Jugadores", Icons.Default.Person),
    Tab(Routes.MATCHES, "Partidos", Icons.AutoMirrored.Filled.List),
    Tab(Routes.STANDINGS, "Clasificación", Icons.Default.Star),
)

@Composable
fun F7MainApp(vm: AppViewModel, team: Team) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = tabs.any { it.route == route }

    fun goToTab(target: String) {
        nav.navigate(target) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = { goToTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Routes.LINEUP,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable(Routes.LINEUP) {
                LineupScreen(
                    vm,
                    team,
                    onAddPlayers = { goToTab(Routes.PLAYERS) },
                    onCustomize = { nav.navigate(Routes.CUSTOMIZE) },
                )
            }
            composable(Routes.STANDINGS) {
                val standingsVm: StandingsViewModel = viewModel(factory = StandingsViewModel.Factory)
                StandingsScreen(standingsVm, teamName = team.name)
            }
            composable(Routes.LEAGUE_IMPORT) {
                val importVm: LeagueImportViewModel = viewModel(factory = LeagueImportViewModel.Factory)
                LeagueImportScreen(importVm, vm, onBack = { nav.popBackStack() })
            }
            composable(Routes.CUSTOMIZE) {
                CustomizeTeamScreen(vm, team, onBack = { nav.popBackStack() })
            }
            composable(Routes.PLAYERS) {
                PlayersScreen(vm)
            }
            composable(Routes.MATCHES) {
                MatchesScreen(
                    vm,
                    onNewMatch = { nav.navigate(Routes.NEW_MATCH) },
                    onOpenMatch = { nav.navigate(Routes.matchDetail(it)) },
                    onImportLeague = { nav.navigate(Routes.LEAGUE_IMPORT) },
                )
            }
            composable(Routes.NEW_MATCH) {
                val newVm: NewMatchViewModel = viewModel(factory = NewMatchViewModel.Factory)
                NewMatchScreen(
                    newVm,
                    teamName = team.name,
                    onBack = { nav.popBackStack() },
                    onCreated = { id ->
                        nav.navigate(Routes.matchDetail(id)) {
                            popUpTo(Routes.NEW_MATCH) { inclusive = true }
                        }
                    },
                )
            }
            composable(
                Routes.MATCH_DETAIL,
                arguments = listOf(navArgument("matchId") { type = NavType.LongType }),
            ) {
                val detailVm: MatchDetailViewModel = viewModel(factory = MatchDetailViewModel.Factory)
                MatchDetailScreen(
                    detailVm,
                    teamName = team.name,
                    crestPath = team.crestPath,
                    onBack = { nav.popBackStack() },
                    onEditLineup = { nav.navigate(Routes.editMatch(detailVm.matchId)) },
                )
            }
            composable(
                Routes.EDIT_MATCH,
                arguments = listOf(navArgument("matchId") { type = NavType.LongType }),
            ) {
                val editVm: NewMatchViewModel = viewModel(factory = NewMatchViewModel.Factory)
                NewMatchScreen(
                    editVm,
                    teamName = team.name,
                    onBack = { nav.popBackStack() },
                    onCreated = { nav.popBackStack() },
                )
            }
        }
    }
}
