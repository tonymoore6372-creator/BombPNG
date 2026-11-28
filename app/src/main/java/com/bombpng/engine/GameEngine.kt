package com.bombpng.engine

import kotlin.random.Random

object GameEngine {
    private val NAMES = listOf("You", "Kila", "Mori", "Tano")
    private const val HAND_SIZE = 7

    private fun wrap(i: Int, n: Int) = ((i % n) + n) % n

    fun newMatch(config: GameConfig, rng: Random): GameState {
        val players = (0..config.opponents).map { Player(it, NAMES[it], it == 0) }
        return beginRound(GameState(config = config, players = players), rng)
    }

    /** Shuffler rotates each round; the player to the shuffler's right cuts and leads. */
    fun beginRound(s: GameState, rng: Random): GameState {
        val n = s.players.size
        val round = s.round + 1
        val shuffler = (round - 1) % n
        val cutter = wrap(shuffler - 1, n)
        return s.copy(
            players = s.players.map { it.copy(hand = emptyList()) },
            deckForCut = Deck.standard52().shuffled(rng),
            drawPile = emptyList(),
            discardPile = emptyList(),
            current = cutter,
            direction = 1,
            penalty = 0,
            round = round,
            shuffler = shuffler,
            cutter = cutter,
            phase = Phase.CUT,
            result = null,
            message = "${s.players[shuffler].name} shuffled the deck."
        )
    }

    fun nextRound(s: GameState, rng: Random): GameState =
        if (s.matchOver) s.copy(phase = Phase.MATCH_OVER) else beginRound(s, rng)

    /** Cut at position 0..51: revealed card becomes the first discard, then 7 cards each are dealt. */
    fun cut(s: GameState, index: Int): GameState {
        if (s.phase != Phase.CUT) return s
        val k = index.coerceIn(0, 51)
        val rotated = s.deckForCut.drop(k) + s.deckForCut.take(k)
        val cutCard = rotated.first()
        val rest = rotated.drop(1)
        var pos = 0
        val dealt = s.players.map { p ->
            val h = rest.subList(pos, pos + HAND_SIZE)
            pos += HAND_SIZE
            p.copy(hand = h)
        }
        val base = s.copy(
            players = dealt,
            drawPile = rest.drop(pos),
            discardPile = listOf(cutCard),
            current = s.cutter,
            phase = Phase.PLAYING,
            message = "${s.players[s.cutter].name} cut ${cutCard.label}."
        )
        return if (cutCard.isBomb) endRound(base, RoundEnd.BOMB_CUT, s.cutter) else base
    }

    fun play(s: GameState, cards: List<Card>): GameState {
        if (s.phase != Phase.PLAYING) return s
        val player = s.players[s.current]
        val err = Rules.validate(cards, s.discardPile.last(), s.penalty)
        if (err != null || !player.hand.containsAll(cards)) return s.copy(message = err ?: "Invalid play.")

        val newHand = player.hand - cards.toSet()
        val players = s.players.toMutableList().also { it[s.current] = player.copy(hand = newHand) }
        val last = cards.last()
        val base = s.copy(
            players = players,
            discardPile = s.discardPile + cards,
            message = "${player.name} played ${cards.joinToString(" ") { it.label }}"
        )
        if (last.isBomb) return endRound(base, RoundEnd.BOMB_PLAYED, player.id)
        if (newHand.isEmpty()) return endRound(base, RoundEnd.HAND_EMPTIED, player.id)

        var penalty = s.penalty
        var next = wrap(s.current + s.direction, players.size)
        var note = ""
        when (last.rank) {
            Rank.TWO -> if (s.penalty > 0) {
                penalty = 0
                note = " — pickup stopped!"
            } else {
                penalty = 2
                note = " — next player must pick up 2!"
            }
            Rank.FOUR -> if (players.size == 2) {
                next = s.current
                note = " — extra turn!"
            } else {
                next = wrap(s.current - s.direction, players.size)
                note = " — back to the previous player!"
            }
            else -> {}
        }
        return base.copy(penalty = penalty, current = next, message = base.message + note)
    }

    /** Draw 1 (only if no normal play), or take the whole stacked penalty. Ends the turn. */
    fun draw(s: GameState, rng: Random): GameState {
        if (s.phase != Phase.PLAYING) return s
        val player = s.players[s.current]
        val top = s.discardPile.last()
        if (s.penalty == 0 && Rules.hasNormalPlay(player.hand, top, 0)) {
            return s.copy(message = "You have a playable card — you can't draw.")
        }
        val count = if (s.penalty > 0) s.penalty else 1
        var draw = s.drawPile
        var disc = s.discardPile
        val got = mutableListOf<Card>()
        repeat(count) {
            if (draw.isEmpty() && disc.size > 1) {
                val keep = disc.last()
                draw = disc.dropLast(1).shuffled(rng)
                disc = listOf(keep)
            }
            if (draw.isNotEmpty()) {
                got += draw.first()
                draw = draw.drop(1)
            }
        }
        val players = s.players.toMutableList().also { it[s.current] = player.copy(hand = player.hand + got) }
        return s.copy(
            players = players,
            drawPile = draw,
            discardPile = disc,
            penalty = 0,
            current = wrap(s.current + s.direction, players.size),
            message = "${player.name} drew ${got.size} card${if (got.size == 1) "" else "s"}."
        )
    }

    private fun endRound(s: GameState, reason: RoundEnd, enderId: Int): GameState {
        val pts = s.players.associate {
            it.id to if (reason == RoundEnd.BOMB_CUT) 0 else Scoring.handPoints(it.hand)
        }
        val players = s.players.map { it.copy(score = it.score + (pts[it.id] ?: 0)) }
        val name = s.players[enderId].name
        val msg = when (reason) {
            RoundEnd.BOMB_CUT -> "BOMB CUT! Instant Round Win!"
            RoundEnd.BOMB_PLAYED -> "BOOM! $name played the 7♥ Bomb!"
            RoundEnd.HAND_EMPTIED -> "$name went out!"
        }
        return s.copy(
            players = players,
            phase = Phase.ROUND_OVER,
            penalty = 0,
            result = RoundResult(reason, enderId, s.players.associate { it.id to it.hand }, pts),
            message = msg
        )
    }

    fun aiStep(s: GameState, rng: Random): GameState = when (val a = AiPlayer.choose(s, rng)) {
        is AiAction.Play -> play(s, a.cards)
        AiAction.Draw -> draw(s, rng)
    }
}
