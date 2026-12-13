package com.f7manager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.f7manager.data.DEFAULT_PLAYER_TEXT_COLOR
import com.f7manager.data.DEFAULT_PRIMARY_COLOR
import com.f7manager.ui.AppViewModel
import com.f7manager.ui.F7MainApp
import com.f7manager.ui.TeamState
import com.f7manager.ui.screens.SetupScreen
import com.f7manager.ui.theme.F7Theme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: AppViewModel = viewModel(factory = AppViewModel.Factory)
            val teamState by vm.team.collectAsStateWithLifecycle()
            val currentTeam = (teamState as? TeamState.Loaded)?.team
            F7Theme(
                primaryColor = currentTeam?.primaryColor ?: DEFAULT_PRIMARY_COLOR,
                playerTextColor = currentTeam?.playerTextColor ?: DEFAULT_PLAYER_TEXT_COLOR,
            ) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    when (val state = teamState) {
                        TeamState.Loading -> Unit
                        is TeamState.Loaded -> {
                            val team = state.team
                            if (team == null) {
                                val players by vm.players.collectAsStateWithLifecycle()
                                SetupScreen(
                                    players = players,
                                    crestPath = vm.setupCrestPath,
                                    crestBusy = vm.crestBusy,
                                    onPickCrest = { vm.pickSetupCrest(it) },
                                    onRemoveCrest = { vm.removeSetupCrest() },
                                    onAddPlayer = { name, number, position -> vm.addPlayer(name, number, position) },
                                    onDeletePlayer = { vm.deletePlayer(it) },
                                    onFinish = { name -> vm.createTeam(name) },
                                )
                            } else {
                                F7MainApp(vm, team)
                            }
                        }
                    }
                }
            }
        }
    }
}
