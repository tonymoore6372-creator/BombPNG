package com.bombpng

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bombpng.engine.Phase
import com.bombpng.ui.GameViewModel
import com.bombpng.ui.screens.CutScreen
import com.bombpng.ui.screens.GameScreen
import com.bombpng.ui.screens.HomeScreen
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

@Composable
fun BombPngApp(vm: GameViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val s = state

    if (s == null) {
        HomeScreen(onStart = vm::startMatch)
        return
    }
    when (s.phase) {
        Phase.CUT -> CutScreen(s, onCut = vm::cut)
        Phase.PLAYING -> GameScreen(
            state = s, selected = selected, error = error,
            onToggle = vm::toggleSelect, onPlay = vm::playSelected,
            onDraw = vm::drawCard, onClear = vm::clearSelection, onQuit = vm::quitToHome
        )
        Phase.ROUND_OVER -> RoundSummaryScreen(s, onNext = vm::nextRound)
        Phase.MATCH_OVER -> MatchOverScreen(s, onPlayAgain = vm::playAgain, onHome = vm::quitToHome)
    }
}
