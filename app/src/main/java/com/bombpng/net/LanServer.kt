package com.bombpng.net

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Hosts a LAN game. One [ServerSocket] accepts joiners; every message is a newline-delimited
 * JSON line. The host is the authoritative game engine for all remote players.
 */
class LanServer(
    private val scope: CoroutineScope,
    private val onAction: (clientId: Int, action: LanProtocol.ClientAction) -> Unit,
    private val onCountChanged: (joinedClients: Int) -> Unit,
    private val onLog: (String) -> Unit = {}
) {
    private class Peer(val id: Int, val socket: Socket, val out: BufferedWriter)

    private var server: ServerSocket? = null
    private val peers = CopyOnWriteArrayList<Peer>()
    private var nextClientId = 1
    private var acceptJob: Job? = null

    val port: Int get() = server?.localPort ?: LanProtocol.PORT
    val clientCount: Int get() = peers.size

    fun start() {
        acceptJob = scope.launch(Dispatchers.IO) {
            val ss = runCatching { ServerSocket(LanProtocol.PORT) }.getOrElse {
                onLog("Could not open port ${LanProtocol.PORT}: ${it.message}")
                return@launch
            }
            server = ss
            onLog("Hosting on port ${ss.localPort}")
            while (isActive) {
                val socket = runCatching { ss.accept() }.getOrNull() ?: break
                val id = synchronized(this@LanServer) { nextClientId++ }
                scope.launch(Dispatchers.IO) { serve(socket, id) }
            }
        }
    }

    private suspend fun serve(socket: Socket, id: Int) {
        val reader = runCatching {
            BufferedReader(InputStreamReader(socket.getInputStream()))
        }.getOrNull() ?: run { socket.close(); return }
        val writer = runCatching {
            BufferedWriter(OutputStreamWriter(socket.getOutputStream()))
        }.getOrNull() ?: run { socket.close(); return }

        val peer = Peer(id, socket, writer)
        peers += peer
        onCountChanged(peers.size)

        // First line must be the join request; answer with the assigned player id.
        val hello = runCatching { reader.readLine() }.getOrNull()
        val action = hello?.let { LanProtocol.decodeAction(it) }
        if (action is LanProtocol.ClientAction.Join) {
            send(peer, LanProtocol.welcome(id, port))
            onAction(id, action)
        } else {
            send(peer, LanProtocol.errorMessage("Expected a join message."))
            drop(peer)
            return
        }

        while (scope.isActive) {
            val line = runCatching { reader.readLine() }.getOrNull() ?: break
            val next = LanProtocol.decodeAction(line) ?: continue
            onAction(id, next)
        }
        drop(peer)
    }

    private fun send(peer: Peer, line: String) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                synchronized(peer.out) {
                    peer.out.write(line)
                    peer.out.write("\n")
                    peer.out.flush()
                }
            }.onFailure { drop(peer) }
        }
    }

    /** Broadcasts one snapshot to every joiner. Each joiner gets the same public view. */
    fun broadcast(line: String) {
        peers.forEach { send(it, line) }
    }

    fun sendTo(clientId: Int, line: String) {
        peers.firstOrNull { it.id == clientId }?.let { send(it, line) }
    }

    private fun drop(peer: Peer) {
        if (peers.remove(peer)) {
            runCatching { peer.socket.close() }
            onCountChanged(peers.size)
        }
    }

    fun stop() {
        acceptJob?.cancel()
        peers.forEach { runCatching { it.socket.close() } }
        peers.clear()
        runCatching { server?.close() }
        server = null
    }

    companion object {
        /** Best LAN IPv4 for the hotspot / Wi-Fi the host is currently on. */
        fun localIpv4(): String? = runCatching {
            Collections.list(NetworkInterface.getNetworkInterfaces())
                .filter { it.isUp && !it.isLoopback }
                .flatMap { Collections.list(it.inetAddresses) }
                .filterIsInstance<Inet4Address>()
                .firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
                ?.hostAddress
        }.getOrNull()

        @Suppress("unused")
        suspend fun resolveHost(): Pair<String, Int>? = withContext(Dispatchers.IO) {
            localIpv4()?.let { it to LanProtocol.PORT }
        }
    }
}
