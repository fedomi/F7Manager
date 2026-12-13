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
            F7Theme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val vm: AppViewModel = viewModel(factory = AppViewModel.Factory)
                    val teamState by vm.team.collectAsStateWithLifecycle()
                    when (val state = teamState) {
                        TeamState.Loading -> Unit
                        is TeamState.Loaded -> {
                            val team = state.team
                            if (team == null) {
                                val players by vm.players.collectAsStateWithLifecycle()
                                SetupScreen(
                                    players = players,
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
