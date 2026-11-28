package com.bombpng.ui.screens

import androidx.compose.runtime.Composable

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bombpng.engine.GameState
import com.bombpng.ui.theme.Gold

@Composable
fun MatchOverScreen(state: GameState, onPlayAgain: () -> Unit, onHome: () -> Unit) {
    val ranked = state.players.sortedBy { it.score }
    val winner = ranked.first()
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
    ) {
        Text("🏆", fontSize = 64.sp)
        Text(
            if (winner.isHuman) "YOU WIN!" else "${winner.name} wins",
            fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = Gold
        )
        Text("Final scores after ${state.round} rounds (lowest wins)")
        ranked.forEachIndexed { i, p ->
            Text("${i + 1}. ${p.name} — ${p.score} pts", fontSize = 18.sp,
                fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal)
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = onPlayAgain, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("PLAY AGAIN") }
        OutlinedButton(onClick = onHome, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("HOME") }
    }
}
