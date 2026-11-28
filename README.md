# Bomb PNG

Android card game · Kotlin 2.2 · Jetpack Compose + Material 3 · MVVM · portrait.

## Structure
```
app/src/main/java/com/bombpng/
├── MainActivity.kt          # hosts Compose, routes by game phase
├── engine/                  # pure Kotlin, no Android imports
│   ├── Models.kt            # Suit, Rank, Card, Deck, Scoring.cardPoints, GameState, RoundResult
│   ├── Rules.kt             # validate(), legalPlays(), hasNormalPlay()
│   ├── GameEngine.kt        # newMatch, cut, play, draw, endRound, nextRound
│   └── AiPlayer.kt          # heuristic opponent
└── ui/
    ├── GameViewModel.kt     # StateFlow state, selection, AI turn loop
    ├── theme/Theme.kt
    ├── components/PlayingCard.kt
    └── screens/             # Home, Cut, Game, RoundSummary, MatchOver
```

## Rule decisions (where the spec was open)
- 7♥ is playable on any turn, even under a stacked +N (it ends the round). It may also be the cover card after 8s/Jacks.
- Stacked 2s accumulate (+2, +4, +6…) and pass to the next player; a player with no 2 takes the whole pile and loses the turn.
- Legal play shapes: one normal card, the bomb, or [8/J leaders…] + one non-8/J cover card; each card must match the previous by suit or rank, first card matches the discard top. Tap cards in the order you want them played.
- 4 reverses; in 1v1 it gives the player an extra turn.
- Drawing is allowed only with no normal play (bomb in hand doesn't block it) or to take a pickup penalty. Drawing ends the turn.
- When the bomb is played, everyone (including the bomber) counts remaining cards; the bomb itself leaves the hand. Bomb cut = everyone scores 0.
- Match ends when any player reaches the target (100/200); lowest total wins.
- Shuffler rotates each round; the player to the shuffler's right cuts and leads.

## Build
Open in Android Studio (it creates the Gradle wrapper), or push to GitHub: `.github/workflows/build.yml` builds the debug APK and runs the unit tests.
Versions (AGP 8.13.0, Kotlin 2.2.20, Compose BOM 2026.11.00) are set in `build.gradle.kts` and `app/build.gradle.kts` — bump if your Studio asks.
# BombPNG
