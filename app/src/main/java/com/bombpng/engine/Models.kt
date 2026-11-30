package com.bombpng.engine

enum class Suit(val symbol: String, val isRed: Boolean) {
    SPADES("♠", false), HEARTS("♥", true), DIAMONDS("♦", true), CLUBS("♣", false)
}

enum class Rank(val label: String) {
    ACE("A"), TWO("2"), THREE("3"), FOUR("4"), FIVE("5"), SIX("6"), SEVEN("7"),
    EIGHT("8"), NINE("9"), TEN("10"), JACK("J"), QUEEN("Q"), KING("K")
}

data class Card(val rank: Rank, val suit: Suit) {
    /** The 7 of Hearts: playable any time, ends the round. */
    val isBomb: Boolean get() = rank == Rank.SEVEN && suit == Suit.HEARTS
    /** 8s and Jacks can never be the last card of a play. */
    val needsCover: Boolean get() = rank == Rank.EIGHT || rank == Rank.JACK
    val label: String get() = rank.label + suit.symbol
}

object Deck {
    fun standard52(): List<Card> =
        Suit.entries.flatMap { s -> Rank.entries.map { r -> Card(r, s) } }
}

object Scoring {
    const val BOMB_IN_HAND = 50

    /** Exact point value of one card left in hand when the round ends. */
    fun cardPoints(card: Card): Int = when {
        card.isBomb -> BOMB_IN_HAND
        else -> when (card.rank) {
            Rank.ACE -> 1
            Rank.TWO -> 20
            Rank.THREE -> 3
            Rank.FOUR -> 20
            Rank.FIVE -> 5
            Rank.SIX -> 6
            Rank.SEVEN -> 7
            Rank.EIGHT -> 8
            Rank.NINE -> 9
            Rank.TEN -> 10
            Rank.JACK -> 45
            Rank.QUEEN -> 2
            Rank.KING -> 4
        }
    }

    fun handPoints(hand: List<Card>): Int = hand.sumOf { cardPoints(it) }
}

data class GameConfig(val opponents: Int = 1, val targetScore: Int = 100)

data class Player(
    val id: Int,
    val name: String,
    val isHuman: Boolean,
    val hand: List<Card> = emptyList(),
    val score: Int = 0
)

enum class Phase { CUT, PLAYING, ROUND_OVER, MATCH_OVER }

enum class RoundEnd { BOMB_PLAYED, HAND_EMPTIED, BOMB_CUT }

data class RoundResult(
    val reason: RoundEnd,
    /** Player who played the bomb / went out / cut the bomb. */
    val enderId: Int,
    val hands: Map<Int, List<Card>>,
    /** Points added to each player's cumulative score this round. */
    val points: Map<Int, Int>
)

data class GameState(
    val config: GameConfig,
    val players: List<Player>,
    val deckForCut: List<Card> = emptyList(),
    val drawPile: List<Card> = emptyList(),
    val discardPile: List<Card> = emptyList(),
    val current: Int = 0,
    /** +1 clockwise, -1 counter-clockwise. */
    val direction: Int = 1,
    /** Stacked 2s: number of cards the next player must pick up. */
    val penalty: Int = 0,
    val round: Int = 0,
    val shuffler: Int = 0,
    val cutter: Int = 0,
    val phase: Phase = Phase.CUT,
    val result: RoundResult? = null,
    val message: String = "",
    /**
     * LAN clients never receive the real draw pile (it would leak card order), only its
     * size. When set, [drawCount] reports this instead of [drawPile].
     */
    val networkDrawCount: Int? = null,
    /** Seat index this device controls. 0 for solo/host; assigned by the host when joining. */
    val localSeat: Int = 0
) {
    val matchOver: Boolean get() = players.any { it.score >= config.targetScore }
    val topCard: Card? get() = discardPile.lastOrNull()
    val drawCount: Int get() = networkDrawCount ?: drawPile.size
}
