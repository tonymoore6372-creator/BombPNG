package com.bombpng.engine

import kotlin.random.Random

sealed interface AiAction {
    data class Play(val cards: List<Card>) : AiAction
    data object Draw : AiAction
}

object AiPlayer {
    fun choose(s: GameState, rng: Random): AiAction {
        val me = s.players[s.current]
        val top = s.discardPile.last()
        val plays = Rules.legalPlays(me.hand, top, s.penalty, 3, 200)
        val bomb = plays.firstOrNull { it.size == 1 && it[0].isBomb }
        val normal = plays.filter { !it.last().isBomb }

        val restPoints = Scoring.handPoints(me.hand.filterNot { it.isBomb })
        val smallestOpp = s.players.filter { it.id != me.id }.minOf { it.hand.size }
        // Bomb when my leftover hand is cheap, someone is about to go out, or a big pickup looms.
        val shouldBomb = bomb != null &&
            (restPoints <= 25 || smallestOpp <= 2 || s.penalty >= 4 || me.hand.size <= 2)

        if (shouldBomb) return AiAction.Play(bomb!!)
        if (normal.isEmpty()) return AiAction.Draw

        // Dump the most points; 2s get a small bonus because they hurt the next player.
        val best = normal.maxByOrNull { p ->
            Scoring.handPoints(p) + (if (p.last().rank == Rank.TWO) 3 else 0) + rng.nextInt(3)
        }!!
        return AiAction.Play(best)
    }
}
