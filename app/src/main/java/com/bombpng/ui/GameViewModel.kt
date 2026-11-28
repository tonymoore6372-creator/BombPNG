package com.bombpng.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bombpng.engine.Card
import com.bombpng.engine.GameConfig
import com.bombpng.engine.GameEngine
import com.bombpng.engine.GameState
import com.bombpng.engine.Phase
import com.bombpng.engine.Rules
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

class GameViewModel : ViewModel() {
    private val rng = Random.Default
    private val _state = MutableStateFlow<GameState?>(null)
    val state: StateFlow<GameState?> = _state.asStateFlow()
    private val _selected = MutableStateFlow<List<Card>>(emptyList())
    val selected: StateFlow<List<Card>> = _selected.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var aiJob: Job? = null
    private var lastConfig = GameConfig()

    fun startMatch(opponents: Int, target: Int) {
        lastConfig = GameConfig(opponents, target)
        resetSelection()
        _state.value = GameEngine.newMatch(lastConfig, rng)
        runAi()
    }

    fun playAgain() = startMatch(lastConfig.opponents, lastConfig.targetScore)

    fun quitToHome() {
        aiJob?.cancel()
        resetSelection()
        _state.value = null
    }

    fun cut(index: Int) {
        _state.update { it?.let { s -> GameEngine.cut(s, index) } }
        runAi()
    }

    fun toggleSelect(card: Card) {
        if (!isHumanTurn()) return
        _error.value = null
        _selected.update { if (card in it) it - card else it + card }
    }

    fun clearSelection() = resetSelection()

    fun playSelected() {
        val s = _state.value ?: return
        if (!isHumanTurn()) return
        val err = Rules.validate(_selected.value, s.discardPile.last(), s.penalty)
        if (err != null) {
            _error.value = err
            return
        }
        _state.value = GameEngine.play(s, _selected.value)
        resetSelection()
        runAi()
    }

    fun drawCard() {
        val s = _state.value ?: return
        if (!isHumanTurn()) return
        val next = GameEngine.draw(s, rng)
        resetSelection()
        _state.value = next
        runAi()
    }

    fun nextRound() {
        _state.update { it?.let { s -> GameEngine.nextRound(s, rng) } }
        resetSelection()
        runAi()
    }

    private fun resetSelection() {
        _selected.value = emptyList()
        _error.value = null
    }

    private fun isHumanTurn(): Boolean {
        val s = _state.value ?: return false
        return s.phase == Phase.PLAYING && s.players[s.current].isHuman
    }

    /** Drives AI cuts and AI turns until it's the human's move (or the round ends). */
    private fun runAi() {
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            while (true) {
                val s = _state.value ?: return@launch
                val aiCuts = s.phase == Phase.CUT && !s.players[s.cutter].isHuman
                val aiPlays = s.phase == Phase.PLAYING && !s.players[s.current].isHuman
                if (!aiCuts && !aiPlays) return@launch
                delay(if (aiCuts) 1300 else 1000)
                if (aiCuts) {
                    val k = rng.nextInt(52)
                    _state.update { it?.let { st -> GameEngine.cut(st, k) } }
                } else {
                    _state.update { it?.let { st -> GameEngine.aiStep(st, rng) } }
                }
            }
        }
    }

    override fun onCleared() {
        aiJob?.cancel()
        super.onCleared()
    }
}
