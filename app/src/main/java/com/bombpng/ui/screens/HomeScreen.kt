package com.bombpng.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HomeScreen(
    onStart: (opponents: Int, target: Int) -> Unit,
    onHost: () -> Unit,
    onJoin: () -> Unit
) {
    var opponents by remember { mutableIntStateOf(1) }
    var target by remember { mutableIntStateOf(100) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("💣", fontSize = 64.sp)
        Text("BOMB PNG", fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
        Text("Dodge the 7♥. Lowest score wins.", color = MaterialTheme.colorScheme.onBackground)

        Text("Game mode", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1 to "1v1", 2 to "1v2", 3 to "1v3").forEach { (n, label) ->
                FilterChip(selected = opponents == n, onClick = { opponents = n }, label = { Text(label) })
            }
        }
        Text("Match ends when someone reaches", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(100, 200).forEach { t ->
                FilterChip(selected = target == t, onClick = { target = t }, label = { Text("$t pts") })
            }
        }
        Button(onClick = { onStart(opponents, target) }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text("START MATCH", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }

        Text("Play with friends (same Wi-Fi / hotspot)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onHost, modifier = Modifier.weight(1f).height(50.dp)) {
                Text("HOST", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = onJoin, modifier = Modifier.weight(1f).height(50.dp)) {
                Text("JOIN", fontWeight = FontWeight.Bold)
            }
        }

        Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium) {
            Text(
                "HOW TO PLAY\n" +
                    "• Match the top card's suit or rank, or draw 1 if you can't.\n" +
                    "• 7♥ = BOMB: play it like any card (suit or rank) to end the round. Caught holding it = 50 pts.\n" +
                    "• 2 = next player picks up 2 (play a 2 to cancel it). 2s and 4s cost 20 pts in hand.\n" +
                    "• 4 = play goes back one player, then clockwise resumes (extra turn in 1v1).\n" +
                    "• 8 and J can't go alone — tap them first, then a matching cover card, then Play.\n" +
                    "• Draw is always available on your turn — it's your call.\n" +
                    "• A=1, 3=3, 5=5, 6=6, 7=7, 8=8, 9=9, 10=10, J=45, Q=2, K=4.",
                modifier = Modifier.padding(14.dp), fontSize = 13.sp, lineHeight = 19.sp
            )
        }
    }
}
