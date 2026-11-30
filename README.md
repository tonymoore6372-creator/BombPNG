# Bomb PNG

Android card game · Kotlin · Jetpack Compose + Material 3 · MVVM · portrait.

Dodge the 7♥. Lowest total score wins.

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
    ├── components/          # PlayingCard (Kalibobo card back), AppFooter
    └── screens/             # Home, Cut, Game, RoundSummary, MatchOver, Multiplayer
net/                         # Kotlin/Java only (no Compose): LAN play
├── LanProtocol.kt           # newline-delimited JSON wire format + GameState codec
├── LanServer.kt             # host: ServerSocket, one thread per joiner, broadcast
├── LanClient.kt             # joiner: forwards actions, receives snapshots
└── QrUtil.kt                # QR generation for the join code

app/src/test/java/com/bombpng/engine/RulesTest.kt   # scoring + validate() unit tests
```

The engine is a pure state machine: every function is `GameState -> GameState` with no
side effects and no Android dependencies, so it can be tested on the JVM.

## Rules

### The bomb
- The **7♥ is the bomb**. Play it to end the round immediately.
- It is **not** a wild card: like any other card it must match the top card's suit or
  rank. It *can* be the cover card after an 8 or Jack, if it matches that card.
- When the bomb is played, every player (including the bomber) counts the points left in
  hand. The bomb itself has already left the bomber's hand.
- If the **cut** reveals the 7♥, the round ends instantly and **everyone scores 0**.
- Holding the 7♥ at the end of a round costs **50 points**.

### 2s and pickups
- A **2** makes the next player pick up 2 cards, unless they play a 2 themselves.
- **2s do not stack.** A 2 played on a live pickup **cancels** it (+2 does not become +4).
- While a pickup is live, a **single 2 is the only legal play** — you cannot play anything
  else, including the bomb. Otherwise you take the 2 cards and lose your turn.
- 2s are worth **20 points** in hand, which is why you want to get rid of them.

### 4s
- A **4** sends play back to the previous player; the player next in order is skipped.
- In **1v1** that means the 4 gives you an **extra turn**.
- 4s are worth **20 points** in hand.

### 8s and Jacks
- An **8 or Jack can never be the last card of a play** — it needs a cover card.
- Shape of a combo: one or more 8/J leaders, then one non-8/J cover card. Each card must
  match the previous card by suit or rank, and the first card must match the discard top.
- Tap cards in the order you want them played; the selection is highlighted in that order.

### Turns and drawing
- Turn order starts with the **cutter** (the player to the shuffler's right) and runs
  clockwise.
- You may **always draw** on your turn, whatever is in your hand — it's your call.
  Drawing ends your turn.
- With a pickup live, drawing means **taking the pickup** instead.
- If the draw pile runs out, the discard pile (all but the top card) is reshuffled into it.

### Scoring
| Card | A | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | J | Q | K | 7♥ |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Points | 1 | 20 | 3 | 20 | 5 | 6 | 7 | 8 | 9 | 10 | **45** | 2 | 4 | **50** |

A full deck totals **603 points**.

### Rounds and the match
- Each round: the shuffler rotates, the player to their right cuts and leads, and 7 cards
  are dealt to each player. The card revealed by the cut starts the discard pile.
- A round ends when the bomb is played, when the bomb is cut, or when a player empties
  their hand. All other players score the cards left in hand.
- The match ends when **any player reaches the target (100 or 200)**; the **lowest total
  wins**.

## Multiplayer (Wi-Fi / hotspot)

2–4 players on the same network. No internet, no account, no server.

- **Host** taps *HOST* on the home screen, turns on the phone's Wi-Fi hotspot (or joins a
  shared Wi-Fi), and shows a **QR code** containing the host's LAN address.
- **Joiners** tap *JOIN* and **scan that QR** (or type the address). The host's phone
  prints the LAN IP on the lobby screen as a fallback.
- The host is the authoritative engine for every seat and broadcasts a full snapshot after
  each move; joiners never run game logic. Turns are rejected unless they come from the
  seat whose turn it is.
- The host starts the match once at least one player has joined.

Protocol: newline-delimited JSON over TCP on port **54321**, cleartext on the local
network only (`usesCleartextTraffic`). Snapshots send each player's own hand and the draw
pile's **size**, never the draw pile's order.

Known limits: players are seated in the order they join; a dropped connection is not yet
rejoined mid-match; Wi-Fi hotspot isolation must be off (most phones default to off).

## Install & update

`applicationId` is fixed (`com.bombpng`) and released builds are signed with one stable key,
so a new APK installs **over** the old one and keeps its data — no uninstall needed.

Two rules keep that true:
1. `versionCode` must increase on every build. It is currently **2**.
2. Every build must use the **same signing key**. `app/build.gradle.kts` uses a release
   keystore when `BOMBPNG_KEYSTORE` is set, and falls back to the debug key otherwise —
   the debug key is stable per workstation, so CI and local builds stay upgradeable
   relative to each other.

Backup/restore rules (`res/xml/backup_rules.xml`, `data_extraction_rules.xml`) let the OS
carry app data across updates.

## Build & test
- **Android Studio** — open the project and run. There is no Gradle wrapper checked in;
  Studio will create/use one.
- **CI** — `.github/workflows/build.yml` runs the unit tests and builds the debug APK on
  every push, and uploads `BombPNG-debug-apk` as an artifact.
- **CLI** — `gradle :app:testDebugUnitTest :app:assembleDebug`

Versions live in `build.gradle.kts` and `app/build.gradle.kts`:
AGP 9.2.1 · Kotlin Compose plugin 2.3.10 · Compose BOM 2026.11.01 · Gradle 9.4.1 (CI) ·
JDK 17 · compileSdk 37.1 · minSdk 24 · targetSdk 36.
Bump these if your Android Studio asks.
