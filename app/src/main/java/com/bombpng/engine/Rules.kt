package com.bombpng.engine

object Rules {
    fun matches(a: Card, b: Card) = a.suit == b.suit || a.rank == b.rank

    /**
     * Validates an ordered play. Returns null if legal, otherwise a human-readable reason.
     * Shape of a legal play: [8/J leaders...] + one cover card, OR a single normal card, OR the bomb.
     */
    fun validate(cards: List<Card>, top: Card, penalty: Int): String? {
        if (cards.isEmpty()) return "Select a card first."
        if (cards.size == 1 && cards[0].isBomb) return null
        if (penalty > 0) {
            return if (cards.size == 1 && cards[0].rank == Rank.TWO) null
            else "Play a single 2 to pass on the +$penalty, or draw."
        }
        val last = cards.last()
        if (last.needsCover) return "8s and Jacks need a cover card played after them."
        if (cards.dropLast(1).any { !it.needsCover }) return "Only 8s and Jacks can lead a combo."
        if (!matches(cards.first(), top)) return "First card must match ${top.label} by suit or rank."
        for (i in 1 until cards.size) {
            val c = cards[i]
            if (!c.isBomb && !matches(cards[i - 1], c)) {
                return "${c.label} doesn't match ${cards[i - 1].label}."
            }
        }
        return null
    }

    /**
     * Enumerates legal plays (bomb included). maxLeaders caps 8/J chain length,
     * limit stops the search early.
     */
    fun legalPlays(
        hand: List<Card>,
        top: Card,
        penalty: Int,
        maxLeaders: Int = 3,
        limit: Int = 300
    ): List<List<Card>> {
        val plays = mutableListOf<List<Card>>()
        hand.firstOrNull { it.isBomb }?.let { plays += listOf(it) }
        if (penalty > 0) {
            hand.filter { it.rank == Rank.TWO }.forEach { plays += listOf(it) }
            return plays
        }

        fun extend(chain: List<Card>, remaining: List<Card>) {
            val prev = chain.last()
            for (c in remaining) {
                if (plays.size >= limit) return
                if (!c.isBomb && !matches(prev, c)) continue
                if (c.needsCover) {
                    if (chain.size < maxLeaders) extend(chain + c, remaining - c)
                } else {
                    plays += (chain + c)
                }
            }
        }

        for (c in hand) {
            if (plays.size >= limit) break
            if (c.isBomb || !matches(c, top)) continue
            if (c.needsCover) extend(listOf(c), hand - c) else plays += listOf(c)
        }
        return plays
    }

    /** True if the player has any non-bomb play (if not, they may draw). */
    fun hasNormalPlay(hand: List<Card>, top: Card, penalty: Int): Boolean =
        legalPlays(hand.filterNot { it.isBomb }, top, penalty, 8, 1).isNotEmpty()
}
