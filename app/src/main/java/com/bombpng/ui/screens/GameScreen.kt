package com.bombpng.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bombpng.engine.Card
import com.bombpng.engine.GameState
import com.bombpng.engine.Phase
import com.bombpng.engine.Player
import com.bombpng.engine.Rules
import com.bombpng.ui.components.CardBack
import com.bombpng.ui.components.PlayingCard
import com.bombpng.ui.theme.BombRed
import com.bombpng.ui.theme.Gold

@Composable
fun GameScreen(
    state: GameState,
    selected: List<Card>,
    error: String?,
    onToggle: (Card) -> Unit,
    onPlay: () -> Unit,
    onDraw: () -> Unit,
    onClear: () -> Unit,
    onQuit: () -> Unit
) {
    val seat = state.localSeat.coerceIn(0, state.players.lastIndex)
    val me = state.players[seat]
    val top = state.discardPile.last()
    val myTurn = state.phase == Phase.PLAYING && state.current == seat
    val sortedHand = remember(me.hand) {
        me.hand.sortedWith(compareBy({ it.suit.ordinal }, { it.rank.ordinal }))
    }
    val playable = remember(me.hand, top, state.penalty, myTurn) {
        if (myTurn) Rules.legalPlays(me.hand, top, state.penalty).flatten().toSet() else emptySet()
    }
    // Drawing is always allowed on your turn: the player decides. With a pickup live,
    // it means taking the pickup.
    val canDraw = myTurn

    Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Round ${state.round} • first to ${state.config.targetScore} ends it • " +
                    if (state.direction == 1) "↻ clockwise" else "↺ counter-clockwise",
                fontSize = 12.sp, modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onQuit) { Text("Quit") }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            state.players.filter { it.id != me.id }
                .forEach { OpponentPanel(it, active = state.players[state.current].id == it.id) }
        }

        Column(
            Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                CardBack(label = "${state.drawCount}", onClick = if (canDraw) onDraw else null)
                PlayingCard(top)
            }
            Spacer(Modifier.height(10.dp))
            if (state.penalty > 0) {
                Text(
                    "+${state.penalty} PICKUP",
                    color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp,
                    modifier = Modifier.background(BombRed, RoundedCornerShape(20.dp)).padding(horizontal = 14.dp, vertical = 4.dp)
                )
                Spacer(Modifier.height(6.dp))
            }
            Text(state.message, textAlign = TextAlign.Center, fontSize = 14.sp)
            Text(
                if (myTurn) "YOUR TURN" else "${state.players[state.current].name} is thinking…",
                color = Gold, fontWeight = FontWeight.Bold
            )
            if (error != null) Text(error, color = Color(0xFFFF8A80), fontSize = 13.sp, textAlign = TextAlign.Center)
        }

        LazyRow(
            contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 18.dp),
            horizontalArrangement = Arrangement.spacedBy((-6).dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(sortedHand, key = { it.label }) { card ->
                val idx = selected.indexOf(card)
                PlayingCard(
                    card,
                    selected = idx >= 0,
                    order = if (idx >= 0) idx + 1 else null,
                    dimmed = myTurn && card !in playable,
                    onClick = { onToggle(card) }
                )
            }
        }
        Text("Your hand: ${me.hand.size} cards • score ${me.score}", fontSize = 12.sp)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onPlay, enabled = myTurn && selected.isNotEmpty(),
                modifier = Modifier.weight(2f).height(50.dp)
            ) { Text(if (selected.size > 1) "PLAY ${selected.size} CARDS" else "PLAY") }
            OutlinedButton(onClick = onDraw, enabled = canDraw, modifier = Modifier.weight(1.4f).height(50.dp)) {
                Text(if (state.penalty > 0) "TAKE ${state.penalty}" else "DRAW")
            }
            OutlinedButton(onClick = onClear, enabled = selected.isNotEmpty(), modifier = Modifier.weight(1f).height(50.dp)) {
                Text("CLEAR")
            }
        }
    }
}

@Composable
private fun OpponentPanel(p: Player, active: Boolean) {
    Column(
        Modifier
            .border(if (active) 2.dp else 0.dp, if (active) Gold else Color.Transparent, RoundedCornerShape(10.dp))
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(p.name, fontWeight = FontWeight.Bold)
        CardBack(width = 36.dp, label = "${p.hand.size}")
        Text("Score ${p.score}", fontSize = 12.sp)
    }
}
