package com.bombpng.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bombpng.engine.Card
import com.bombpng.engine.GameConfig
import com.bombpng.engine.GameEngine
import com.bombpng.engine.GameState
import com.bombpng.engine.Phase
import com.bombpng.engine.Player
import com.bombpng.engine.Rules
import com.bombpng.net.LanClient
import com.bombpng.net.LanProtocol
import com.bombpng.net.LanServer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

/** How a match is being played. */
enum class GameMode { SOLO, HOST, JOIN }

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

    // ---- LAN state ----
    var mode: GameMode = GameMode.SOLO
        private set

    /** Seat index this device controls. */
    var myPlayerId: Int = 0
        private set

    private var server: LanServer? = null
    private var client: LanClient? = null

    private val _hostIp = MutableStateFlow<String?>(null)
    val hostIp: StateFlow<String?> = _hostIp.asStateFlow()
    private val _joinedCount = MutableStateFlow(0)
    val joinedCount: StateFlow<Int> = _joinedCount.asStateFlow()
    private val _netLog = MutableStateFlow<String?>(null)
    val netLog: StateFlow<String?> = _netLog.asStateFlow()

    /** 2–4 players total, so 1–3 opponents. */
    fun startMatch(opponents: Int, target: Int) {
        stopNetwork()
        mode = GameMode.SOLO
        myPlayerId = 0
        lastConfig = GameConfig(opponents.coerceIn(1, 3), target)
        resetSelection()
        _state.value = GameEngine.newMatch(lastConfig, rng)
        runAi()
    }

    fun playAgain() {
        when (mode) {
            GameMode.SOLO -> startMatch(lastConfig.opponents, lastConfig.targetScore)
            GameMode.HOST -> {
                // Same table plays another match with the existing seats.
                val s = _state.value
                if (s != null) {
                    val cleared = s.copy(
                        players = s.players.map { it.copy(score = 0, hand = emptyList()) },
                        round = 0
                    )
                    _state.value = GameEngine.beginRound(cleared, rng)
                    broadcast()
                }
            }
            GameMode.JOIN -> Unit // the host re-deals
        }
    }

    fun quitToHome() {
        stopNetwork()
        aiJob?.cancel()
        resetSelection()
        _state.value = null
    }

    // ---------------- LAN: host ----------------

    /** Opens the local server and waits in the lobby. The match starts when the host says so. */
    fun hostGame(target: Int) {
        stopNetwork()
        mode = GameMode.HOST
        myPlayerId = 0
        lastConfig = GameConfig(1, target)
        resetSelection()
        _state.value = null
        _joinedCount.value = 0
        _netLog.value = null
        _hostIp.value = LanServer.localIpv4()

        server = LanServer(
            scope = viewModelScope,
            onAction = { clientId, action -> onClientAction(clientId, action) },
            onCountChanged = { _joinedCount.value = it },
            onLog = { _netLog.value = it }
        ).also { it.start() }
        _hostIp.value = LanServer.localIpv4()
    }

    /** Host taps "Start": build the seating from the host + everyone who joined. */
    fun startHostedMatch() {
        if (mode != GameMode.HOST) return
        val opps = _joinedCount.value.coerceIn(1, 3)
        lastConfig = GameConfig(opps, lastConfig.targetScore)
        val names = listOf("You", "Kila", "Mori", "Tano").take(opps + 1)
        val seatNames = names.toMutableList()
        // Remote seats are played by the people who joined; keep the default names for now.
        val fresh = GameEngine.newMatch(lastConfig, rng).copy(
            players = (0..opps).map { i -> Player(i, seatNames[i], isHuman = i == 0) }
        )
        // Re-deal so seating and turn order match the player list.
        _state.value = GameEngine.beginRound(fresh, rng)
        broadcast()
    }

    private fun onClientAction(clientId: Int, action: LanProtocol.ClientAction) {
        val s = _state.value
        when (action) {
            is LanProtocol.ClientAction.Join -> {
                broadcast()
                _netLog.value = "${action.name} joined"
            }
            LanProtocol.ClientAction.NextRound -> {
                if (s != null && s.phase == Phase.ROUND_OVER) {
                    _state.update { st -> st?.let { GameEngine.nextRound(it, rng) } }
                    broadcast()
                }
            }
            else -> {
                if (s == null) return
                // Only the seat the host assigned to this client may act for it.
                val seat = seatForClient(clientId) ?: return
                val myMove = if (s.phase == Phase.CUT) s.cutter == seat else s.current == seat
                if (!myMove) {
                    server?.sendTo(clientId, LanProtocol.errorMessage("It's not your turn."))
                    return
                }
                applyRemoteAction(s, seat, action)
            }
        }
    }

    /** Remote seats fill in the order clients joined: 1, 2, 3. */
    private fun seatForClient(clientId: Int): Int? = if (clientId in 1..3) clientId else null

    private fun applyRemoteAction(s: GameState, seat: Int, action: LanProtocol.ClientAction) {
        val next = when (action) {
            is LanProtocol.ClientAction.Play -> GameEngine.play(s.copy(current = seat), action.cards)
            is LanProtocol.ClientAction.Cut -> GameEngine.cut(s, action.index)
            LanProtocol.ClientAction.Draw -> GameEngine.draw(s.copy(current = seat), rng)
            else -> s
        }
        _state.value = next
        pushError(seat, next)
        broadcast()
        runAi()
    }

    /** Forward a message back to the one client that made a bad move. */
    private fun pushError(seat: Int, s: GameState) {
        server?.sendTo(seat, LanProtocol.errorMessage(s.message))
    }

    private fun broadcast() {
        val s = _state.value ?: return
        server?.broadcast(LanProtocol.encodeState(s))
    }

    // ---------------- LAN: join ----------------

    fun joinGame(host: String, port: Int, name: String) {
        stopNetwork()
        mode = GameMode.JOIN
        // The host owns the match config; snapshots carry it, so nothing local to set.
        resetSelection()
        _state.value = null
        client = LanClient(
            scope = viewModelScope,
            host = host,
            port = port,
            playerName = name,
            onState = { snapshot ->
                _state.value = snapshot.copy(localSeat = myPlayerId.coerceAtLeast(0))
            },
            onAssigned = { id -> myPlayerId = id },
            onError = { _error.value = it },
            onDisconnected = { _netLog.value = "Disconnected from host" }
        ).also { it.connect() }
    }

    // ---------------- shared actions ----------------

    fun cut(index: Int) {
        when (mode) {
            GameMode.JOIN -> client?.cut(index)
            GameMode.HOST -> {
                _state.update { it?.let { s -> GameEngine.cut(s, index) } }
                broadcast(); runAi()
            }
            GameMode.SOLO -> {
                _state.update { it?.let { s -> GameEngine.cut(s, index) } }
                runAi()
            }
        }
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
        val cards = _selected.value
        resetSelection()
        when (mode) {
            GameMode.JOIN -> client?.play(cards)
            GameMode.HOST -> { _state.value = GameEngine.play(s, cards); broadcast(); runAi() }
            GameMode.SOLO -> { _state.value = GameEngine.play(s, cards); runAi() }
        }
    }

    fun drawCard() {
        val s = _state.value ?: return
        if (!isHumanTurn()) return
        resetSelection()
        when (mode) {
            GameMode.JOIN -> client?.draw()
            GameMode.HOST -> {
                _state.value = GameEngine.draw(s, rng); broadcast(); runAi()
            }
            GameMode.SOLO -> {
                _state.value = GameEngine.draw(s, rng); runAi()
            }
        }
    }

    fun nextRound() {
        when (mode) {
            GameMode.JOIN -> {
                // The host applies the transition; a joiner just asks for it.
                if (_state.value?.phase == Phase.ROUND_OVER) client?.nextRound()
            }
            GameMode.HOST -> {
                _state.update { it?.let { s -> GameEngine.nextRound(s, rng) } }
                broadcast(); runAi()
            }
            GameMode.SOLO -> {
                _state.update { it?.let { s -> GameEngine.nextRound(s, rng) } }
                resetSelection(); runAi()
            }
        }
    }

    private fun resetSelection() {
        _selected.value = emptyList()
        _error.value = null
    }

    private fun isHumanTurn(): Boolean {
        val s = _state.value ?: return false
        if (s.phase == Phase.CUT) return s.cutter == myPlayerId
        if (s.phase != Phase.PLAYING) return false
        return s.current == myPlayerId
    }

    /** Drives AI seats. In LAN play every non-host seat is remote, so the AI never runs. */
    private fun runAi() {
        if (mode != GameMode.SOLO) return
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

    private fun stopNetwork() {
        client?.disconnect(); client = null
        server?.stop(); server = null
        _joinedCount.value = 0
        _hostIp.value = null
        _netLog.value = null
        myPlayerId = 0
        mode = GameMode.SOLO
    }

    override fun onCleared() {
        aiJob?.cancel()
        stopNetwork()
        super.onCleared()
    }
}
