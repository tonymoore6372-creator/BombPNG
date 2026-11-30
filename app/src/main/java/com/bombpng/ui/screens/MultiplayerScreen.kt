package com.bombpng.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bombpng.net.LanProtocol
import com.bombpng.net.QrUtil
import com.bombpng.ui.theme.Gold
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

/**
 * Host's lobby: shows the Wi-Fi/hotspot address as a scannable QR, how many friends have
 * joined, and the start button. Up to 4 players total.
 */
@Composable
fun HostLobbyScreen(
    ip: String?,
    joined: Int,
    target: Int,
    log: String?,
    onTarget: (Int) -> Unit,
    onStart: () -> Unit,
    onCancel: () -> Unit
) {
    val joinUri = ip?.let { LanProtocol.joinUri(it, LanProtocol.PORT) }
    val qr = remember(joinUri) { joinUri?.let { QrUtil.encode(it, 720)?.asImageBitmap() } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("HOSTING", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Gold)
        Text(
            "Turn on your phone's Wi-Fi hotspot, then have friends scan this code.",
            textAlign = TextAlign.Center, fontSize = 13.sp
        )

        if (qr != null) {
            Surface(color = Color.White, shape = RoundedCornerShape(12.dp)) {
                Image(
                    bitmap = qr,
                    contentDescription = "Scan to join the game",
                    modifier = Modifier.padding(12.dp).size(260.dp)
                )
            }
            Text("Joined: $joined / 3", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(ip ?: "", fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f))
        } else {
            CircularProgressIndicator()
            Text(
                "No Wi-Fi address yet. Turn on a hotspot or connect to Wi-Fi, then reopen this screen.",
                textAlign = TextAlign.Center, fontSize = 13.sp
            )
        }

        Text("Match ends at", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(100, 200).forEach { t ->
                FilterChip(selected = target == t, onClick = { onTarget(t) }, label = { Text("$t pts") })
            }
        }

        if (log != null && joined == 0) {
            Text(log, fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
        }

        Button(
            onClick = onStart,
            enabled = joined >= 1,
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) {
            Text(
                if (joined >= 1) "START GAME ($joined joined)" else "WAITING FOR PLAYERS",
                fontWeight = FontWeight.Bold
            )
        }
        TextButton(onClick = onCancel) { Text("Back") }
    }
}

/** Joiner's screen: scan the host's QR, or type the address by hand. */
@Composable
fun JoinScreen(
    errorText: String?,
    connecting: Boolean,
    onJoin: (host: String, port: Int, name: String) -> Unit,
    onCancel: () -> Unit
) {
    var name by remember { mutableStateOf("Player") }
    var manual by remember { mutableStateOf("") }
    var scanned by remember { mutableStateOf<String?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val text = result.contents
        if (text != null) {
            val parsed = LanProtocol.parseJoinUri(text)
            if (parsed != null) {
                scanned = "${parsed.first}:${parsed.second}"
                localError = null
                onJoin(parsed.first, parsed.second, name)
            } else {
                localError = "That QR code isn't a Bomb PNG game."
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("JOIN GAME", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Gold)
        Text(
            "Both phones must be on the same Wi-Fi or the host's hotspot.",
            textAlign = TextAlign.Center, fontSize = 13.sp
        )

        OutlinedTextField(
            value = name, onValueChange = { name = it.take(12) },
            label = { Text("Your name") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                val opts = ScanOptions().apply {
                    setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                    setPrompt("Scan the host's QR code")
                    setBeepEnabled(false)
                    setOrientationLocked(true)
                }
                scanner.launch(opts)
            },
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) { Text("📷 SCAN QR CODE", fontWeight = FontWeight.Bold) }

        Text("— or enter the address —", fontSize = 12.sp)

        OutlinedTextField(
            value = manual, onValueChange = { manual = it.trim() },
            label = { Text("192.168.43.1") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(
            onClick = {
                val host = manual.substringBefore(':', manual)
                val port = manual.substringAfter(':', "").toIntOrNull() ?: LanProtocol.PORT
                if (host.isNotBlank()) onJoin(host, port, name)
            },
            enabled = manual.isNotBlank() && !connecting,
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text("CONNECT") }

        if (connecting) {
            CircularProgressIndicator()
            Text("Connecting…", fontSize = 13.sp)
        }
        if (scanned != null) Text("Joining $scanned", fontSize = 12.sp)
        val shownError = localError ?: errorText
        if (shownError != null) {
            Text(
                shownError, color = Color(0xFFFF8A80), fontSize = 13.sp, textAlign = TextAlign.Center,
                modifier = Modifier.background(Color(0x33FF0000), RoundedCornerShape(8.dp)).padding(10.dp)
            )
        }
        TextButton(onClick = onCancel) { Text("Back") }
    }
}
