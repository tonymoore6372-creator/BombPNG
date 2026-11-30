package com.bombpng

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bombpng.engine.GameState
import com.bombpng.engine.Phase
import com.bombpng.ui.GameViewModel
import com.bombpng.ui.components.AppFooter
import com.bombpng.ui.screens.CutScreen
import com.bombpng.ui.screens.GameScreen
import com.bombpng.ui.screens.HomeScreen
import com.bombpng.ui.screens.HostLobbyScreen
import com.bombpng.ui.screens.JoinScreen
import com.bombpng.ui.screens.MatchOverScreen
import com.bombpng.ui.screens.RoundSummaryScreen
import com.bombpng.ui.theme.BombPngTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            BombPngTheme {
                Surface(Modifier.fillMaxSize().safeDrawingPadding(), color = MaterialTheme.colorScheme.background) {
                    BombPngApp()
                }
            }
        }
    }
}

private enum class Route { HOME, HOST_LOBBY, JOIN }

@Composable
fun BombPngApp(vm: GameViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val hostIp by vm.hostIp.collectAsStateWithLifecycle()
    val joined by vm.joinedCount.collectAsStateWithLifecycle()
    val netLog by vm.netLog.collectAsStateWithLifecycle()

    var route by remember { mutableStateOf(Route.HOME) }
    var target by remember { mutableIntStateOf(100) }

    val s = state

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth()) {
            when {
                s != null -> GameFlow(
                    s = s, selected = selected, error = error, vm = vm
                )

                route == Route.HOST_LOBBY -> HostLobbyScreen(
                    ip = hostIp,
                    joined = joined,
                    target = target,
                    log = netLog,
                    onTarget = { target = it },
                    onStart = { vm.startHostedMatch() },
                    onCancel = { vm.quitToHome(); route = Route.HOME }
                )

                route == Route.JOIN -> JoinScreen(
                    errorText = error,
                    connecting = error == null && netLog == null,
                    onJoin = { host, port, name -> vm.joinGame(host, port, name) },
                    onCancel = { vm.quitToHome(); route = Route.HOME }
                )

                else -> HomeScreen(
                    onStart = { opponents, t -> route = Route.HOME; vm.startMatch(opponents, t) },
                    onHost = { vm.hostGame(target); route = Route.HOST_LOBBY },
                    onJoin = { route = Route.JOIN }
                )
            }
        }
        AppFooter()
    }
}

@Composable
private fun GameFlow(s: GameState, selected: List<com.bombpng.engine.Card>, error: String?, vm: GameViewModel) {
    when (s.phase) {
        Phase.CUT -> CutScreen(
            state = s,
            onCut = vm::cut,
            // In LAN play only the host seat may cut; everyone else watches.
            canCut = s.cutter == s.localSeat
        )
        Phase.PLAYING -> GameScreen(
            state = s, selected = selected, error = error,
            onToggle = vm::toggleSelect, onPlay = vm::playSelected,
            onDraw = vm::drawCard, onClear = vm::clearSelection, onQuit = vm::quitToHome
        )
        Phase.ROUND_OVER -> RoundSummaryScreen(s, onNext = vm::nextRound)
        Phase.MATCH_OVER -> MatchOverScreen(s, onPlayAgain = vm::playAgain, onHome = vm::quitToHome)
    }
}
