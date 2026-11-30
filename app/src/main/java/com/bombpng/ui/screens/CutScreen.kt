package com.bombpng.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bombpng.engine.GameState
import com.bombpng.ui.theme.Gold
import kotlin.math.roundToInt

@Composable
fun CutScreen(state: GameState, onCut: (Int) -> Unit, canCut: Boolean = true) {
    val cutter = state.players[state.cutter]
    val shuffler = state.players[state.shuffler]
    var pos by remember { mutableIntStateOf(26) }

    Column(
        Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("ROUND ${state.round}", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Gold)
        Spacer(Modifier.height(8.dp))
        Text("${shuffler.name} shuffled the deck.")
        Text(if (canCut) "You are to the right — cut the deck!" else "${cutter.name} is cutting…")
        Spacer(Modifier.height(24.dp))

        if (canCut) {
            Text("Cut position: $pos", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().height(80.dp)) {
                repeat(52) { i ->
                    Box(
                        Modifier.weight(1f).fillMaxHeight().padding(horizontal = 0.5.dp)
                            .background(if (i == pos) Gold else Color(0xFFEEEEEE))
                            .clickable { pos = i }
                    )
                }
            }
            Slider(
                value = pos.toFloat(),
                onValueChange = { pos = it.roundToInt().coerceIn(0, 51) },
                valueRange = 0f..51f,
                steps = 50
            )
            Text("Tap the deck or drag the slider (0–51).", fontSize = 12.sp)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { onCut(pos) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("CUT DECK", fontWeight = FontWeight.Bold)
            }
        } else {
            CircularProgressIndicator()
        }
    }
}
