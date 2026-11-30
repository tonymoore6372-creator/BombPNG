package com.bombpng.net

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Joins a hosted LAN game. Runs no game logic: it forwards actions to the host and emits
 * every snapshot the host broadcasts.
 */
class LanClient(
    private val scope: CoroutineScope,
    private val host: String,
    private val port: Int,
    private val playerName: String,
    private val onState: (com.bombpng.engine.GameState) -> Unit,
    private val onAssigned: (playerId: Int) -> Unit,
    private val onError: (String) -> Unit,
    private val onDisconnected: () -> Unit
) {
    private var socket: Socket? = null
    private var out: BufferedWriter? = null
    private var job: Job? = null

    /** Player index assigned by the host; used to know which seat is "mine". */
    @Volatile var myPlayerId: Int = -1
        private set

    val isConnecting: Boolean get() = socket == null

    fun connect() {
        job = scope.launch(Dispatchers.IO) {
            val sock = runCatching {
                Socket().apply { connect(InetSocketAddress(host, port), 4000) }
            }.getOrElse {
                onError("Couldn't reach $host:$port. Same Wi-Fi/hotspot? ${it.message}")
                onDisconnected()
                return@launch
            }
            socket = sock
            val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream()))
            val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
            out = writer
            runCatching {
                writer.write(LanProtocol.joinMessage(playerName))
                writer.write("\n")
                writer.flush()
            }

            while (isActive) {
                val line = runCatching { reader.readLine() }.getOrNull() ?: break
                val o = runCatching { org.json.JSONObject(line) }.getOrNull()
                when (o?.optString("t")) {
                    "welcome" -> {
                        myPlayerId = o.optInt("id")
                        onAssigned(myPlayerId)
                    }
                    "error" -> onError(o.optString("m", "Host error."))
                    "state" -> LanProtocol.decodeState(line)?.let(onState)
                }
            }
            onDisconnected()
        }
    }

    private fun send(line: String) {
        val w = out ?: return
        scope.launch(Dispatchers.IO) {
            runCatching {
                synchronized(w) {
                    w.write(line)
                    w.write("\n")
                    w.flush()
                }
            }
        }
    }

    fun play(cards: List<com.bombpng.engine.Card>) = send(LanProtocol.playMessage(cards))
    fun cut(index: Int) = send(LanProtocol.cutMessage(index))
    fun draw() = send(LanProtocol.drawMessage())
    fun nextRound() = send(LanProtocol.nextMessage())

    fun disconnect() {
        job?.cancel()
        runCatching { socket?.close() }
        socket = null
        out = null
    }
}
