package com.bombpng.ui.screens

import androidx.compose.runtime.Composable

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bombpng.engine.GameState
import com.bombpng.engine.RoundEnd
import com.bombpng.engine.Scoring
import com.bombpng.ui.components.PlayingCard
import com.bombpng.ui.theme.BombRed
import com.bombpng.ui.theme.Gold

@Composable
fun RoundSummaryScreen(state: GameState, onNext: () -> Unit) {
    val result = state.result ?: return
    val ender = state.players[result.enderId].name
    val banner = when (result.reason) {
        RoundEnd.BOMB_CUT -> "💥 BOMB CUT! Instant Round Win!"
        RoundEnd.BOMB_PLAYED -> "💣 BOOM! $ender played the 7♥ Bomb!"
        RoundEnd.HAND_EMPTIED -> "🏁 $ender went out!"
    }
    val sub = when (result.reason) {
        RoundEnd.BOMB_CUT -> "$ender revealed the 7♥ on the cut. Everyone scores 0 this round."
        RoundEnd.BOMB_PLAYED -> "Every player counts the cards left in hand."
        RoundEnd.HAND_EMPTIED -> "Everyone else counts the cards left in hand."
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            banner, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
            color = Color.White,
            modifier = Modifier.fillMaxWidth()
                .padding(vertical = 4.dp)
        )
        Text(sub, textAlign = TextAlign.Center, fontSize = 13.sp)
        Text("Round ${state.round} breakdown", color = Gold, fontWeight = FontWeight.Bold)

        state.players.forEach { p ->
            val hand = result.hands[p.id].orEmpty()
            val pts = result.points[p.id] ?: 0
            Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium) {
                Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("+$pts", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp,
                            color = if (pts == 0) Color(0xFF69F0AE) else Color(0xFFFF8A80))
                    }
                    if (hand.isEmpty()) {
                        Text("No cards left", fontSize = 12.sp)
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(hand, key = { it.label }) { c ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    PlayingCard(c, width = 40.dp)
                                    Text("${Scoring.cardPoints(c)}", fontSize = 11.sp,
                                        color = if (c.isBomb) BombRed else Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    Text("Total: ${p.score} / ${state.config.targetScore}", fontSize = 12.sp)
                }
            }
        }

        Text("Scoreboard (lowest wins)", color = Gold, fontWeight = FontWeight.Bold)
        state.players.sortedBy { it.score }.forEachIndexed { i, p ->
            Text("${i + 1}. ${p.name} — ${p.score}")
        }

        Button(onClick = onNext, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(if (state.matchOver) "SEE FINAL RESULTS" else "NEXT ROUND", fontWeight = FontWeight.Bold)
        }
    }
}
