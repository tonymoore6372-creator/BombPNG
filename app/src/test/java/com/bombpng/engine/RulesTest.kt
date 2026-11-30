package com.bombpng.engine

import org.junit.Assert.*
import org.junit.Test

class RulesTest {
    private fun c(r: Rank, s: Suit) = Card(r, s)

    @Test fun scoringMatchesSpec() {
        assertEquals(50, Scoring.cardPoints(c(Rank.SEVEN, Suit.HEARTS)))
        assertEquals(7, Scoring.cardPoints(c(Rank.SEVEN, Suit.CLUBS)))
        assertEquals(20, Scoring.cardPoints(c(Rank.TWO, Suit.SPADES)))
        assertEquals(20, Scoring.cardPoints(c(Rank.FOUR, Suit.SPADES)))
        assertEquals(45, Scoring.cardPoints(c(Rank.JACK, Suit.HEARTS)))
        assertEquals(2, Scoring.cardPoints(c(Rank.QUEEN, Suit.HEARTS)))
        assertEquals(4, Scoring.cardPoints(c(Rank.KING, Suit.HEARTS)))
        assertEquals(1, Scoring.cardPoints(c(Rank.ACE, Suit.HEARTS)))
        // A=1 2=20 3=3 4=20 5=5 6=6 7=7(x3)+7H=50 8=8 9=9 10=10 J=45 Q=2 K=4
        assertEquals(603, Scoring.handPoints(Deck.standard52()))
    }

    @Test fun deckHas52UniqueCards() = assertEquals(52, Deck.standard52().toSet().size)

    @Test fun loneEightIsIllegal() {
        val top = c(Rank.KING, Suit.CLUBS)
        assertNotNull(Rules.validate(listOf(c(Rank.EIGHT, Suit.CLUBS)), top, 0))
    }

    @Test fun eightWithCoverIsLegal() {
        val top = c(Rank.KING, Suit.CLUBS)
        assertNull(Rules.validate(listOf(c(Rank.EIGHT, Suit.CLUBS), c(Rank.NINE, Suit.CLUBS)), top, 0))
    }

    @Test fun bombMustMatchSuitOrRank() {
        assertNull(Rules.validate(listOf(c(Rank.SEVEN, Suit.HEARTS)), c(Rank.KING, Suit.HEARTS), 0))
        assertNotNull(Rules.validate(listOf(c(Rank.SEVEN, Suit.HEARTS)), c(Rank.KING, Suit.CLUBS), 0))
        assertNotNull(Rules.validate(listOf(c(Rank.SEVEN, Suit.HEARTS)), c(Rank.KING, Suit.CLUBS), 4))
    }

    @Test fun penaltyOnlyAllowsTwo() {
        val top = c(Rank.TWO, Suit.CLUBS)
        assertNull(Rules.validate(listOf(c(Rank.TWO, Suit.HEARTS)), top, 2))
        assertNotNull(Rules.validate(listOf(c(Rank.NINE, Suit.CLUBS)), top, 2))
    }
}
