package com.bombpng.net

import com.bombpng.engine.Card
import com.bombpng.engine.GameConfig
import com.bombpng.engine.GameState
import com.bombpng.engine.Phase
import com.bombpng.engine.Player
import com.bombpng.engine.Rank
import com.bombpng.engine.RoundEnd
import com.bombpng.engine.RoundResult
import com.bombpng.engine.Suit
import org.json.JSONArray
import org.json.JSONObject

/**
 * Wire format for LAN play. Every message is a single JSON object on its own line
 * (newline-delimited JSON over a plain TCP socket).
 *
 * Host -> everyone : {"t":"state", ...} / {"t":"welcome",...} / {"t":"error","m":"..."}
 * Client -> host   : {"t":"join","n":"Kila"} / {"t":"cut","i":5} / {"t":"play","c":[...]} / {"t":"draw"} / {"t":"next"}
 */
object LanProtocol {
    const val PORT = 54321
    const val SCHEME = "bombpng"
    private const val MAX_LINE = 1 shl 16

    fun joinUri(host: String, port: Int): String = "$SCHEME://join?host=$host&port=$port"

    /** Parses a scanned QR payload. Returns host to port, or null if it isn't one of ours. */
    fun parseJoinUri(raw: String): Pair<String, Int>? {
        val text = raw.trim()
        if (!text.startsWith("$SCHEME://", ignoreCase = true)) return null
        val query = text.substringAfter('?', "")
        if (query.isBlank()) return null
        var host: String? = null
        var port = PORT
        query.split('&').forEach { part ->
            val k = part.substringBefore('=', "")
            val v = part.substringAfter('=', "")
            when (k) {
                "host" -> host = v.trim()
                "port" -> v.trim().toIntOrNull()?.let { port = it }
            }
        }
        return host?.takeIf { it.isNotEmpty() }?.let { it to port }
    }

    // ---------- encoding ----------

    fun cardToString(c: Card): String = "${c.rank.name}-${c.suit.name}"

    fun stringToCard(s: String): Card? {
        val r = s.substringBefore('-', "")
        val su = s.substringAfter('-', "")
        val rank = Rank.entries.firstOrNull { it.name == r } ?: return null
        val suit = Suit.entries.firstOrNull { it.name == su } ?: return null
        return Card(rank, suit)
    }

    private fun cardsToJson(cards: List<Card>) = JSONArray().apply {
        cards.forEach { put(cardToString(it)) }
    }

    private fun cardsFromJson(a: JSONArray?): List<Card> {
        if (a == null) return emptyList()
        return (0 until a.length()).mapNotNull { stringToCard(a.optString(it)) }
    }

    fun encodeState(s: GameState): String = JSONObject().apply {
        put("t", "state")
        put("round", s.round)
        put("current", s.current)
        put("direction", s.direction)
        put("penalty", s.penalty)
        put("shuffler", s.shuffler)
        put("cutter", s.cutter)
        put("phase", s.phase.name)
        put("message", s.message)
        put("drawCount", s.drawCount)
        put("config", JSONObject().put("opponents", s.config.opponents).put("target", s.config.targetScore))
        put("players", JSONArray().apply {
            s.players.forEach { p ->
                put(
                    JSONObject()
                        .put("id", p.id)
                        .put("name", p.name)
                        .put("isHuman", p.isHuman)
                        .put("score", p.score)
                        .put("hand", cardsToJson(p.hand))
                )
            }
        })
        put("discard", cardsToJson(s.discardPile))
        s.result?.let { r ->
            put(
                "result", JSONObject()
                    .put("reason", r.reason.name)
                    .put("enderId", r.enderId)
                    .put("hands", JSONObject().apply {
                        r.hands.forEach { (id, hand) -> put(id.toString(), cardsToJson(hand)) }
                    })
                    .put("points", JSONObject().apply {
                        r.points.forEach { (id, pts) -> put(id.toString(), pts) }
                    })
            )
        }
    }.toString()

    fun decodeState(line: String): GameState? {
        val o = runCatching { JSONObject(line) }.getOrNull() ?: return null
        if (o.optString("t") != "state") return null

        val players = mutableListOf<Player>()
        val arr = o.optJSONArray("players") ?: return null
        for (i in 0 until arr.length()) {
            val p = arr.optJSONObject(i) ?: continue
            players += Player(
                id = p.optInt("id"),
                name = p.optString("name"),
                isHuman = p.optBoolean("isHuman"),
                hand = cardsFromJson(p.optJSONArray("hand")),
                score = p.optInt("score")
            )
        }

        val cfg = o.optJSONObject("config")
        val resultObj = o.optJSONObject("result")
        val result = resultObj?.let { r ->
            val hands = mutableMapOf<Int, List<Card>>()
            r.optJSONObject("hands")?.let { h ->
                h.keys().forEach { k -> hands[k.toInt()] = cardsFromJson(h.optJSONArray(k)) }
            }
            val points = mutableMapOf<Int, Int>()
            r.optJSONObject("points")?.let { pts ->
                pts.keys().forEach { k -> points[k.toInt()] = pts.optInt(k) }
            }
            RoundResult(
                reason = RoundEnd.entries.firstOrNull { it.name == r.optString("reason") }
                    ?: RoundEnd.HAND_EMPTIED,
                enderId = r.optInt("enderId"),
                hands = hands,
                points = points
            )
        }

        val drawCount = o.optInt("drawCount", 0)
        return GameState(
            config = GameConfig(
                opponents = cfg?.optInt("opponents") ?: (players.size - 1),
                targetScore = cfg?.optInt("target") ?: 100
            ),
            players = players,
            drawPile = emptyList(),
            networkDrawCount = drawCount,
            discardPile = cardsFromJson(o.optJSONArray("discard")),
            current = o.optInt("current"),
            direction = o.optInt("direction", 1),
            penalty = o.optInt("penalty"),
            round = o.optInt("round"),
            shuffler = o.optInt("shuffler"),
            cutter = o.optInt("cutter"),
            phase = Phase.entries.firstOrNull { it.name == o.optString("phase") } ?: Phase.PLAYING,
            result = result,
            message = o.optString("message")
        )
    }

    fun joinMessage(name: String) = JSONObject().put("t", "join").put("n", name).toString()
    fun welcome(playerId: Int, port: Int) =
        JSONObject().put("t", "welcome").put("id", playerId).put("port", port).toString()

    fun playMessage(cards: List<Card>) = JSONObject().put("t", "play").put("c", cardsToJson(cards)).toString()
    fun cutMessage(index: Int) = JSONObject().put("t", "cut").put("i", index).toString()
    fun drawMessage() = JSONObject().put("t", "draw").toString()
    fun nextMessage() = JSONObject().put("t", "next").toString()
    fun errorMessage(text: String) = JSONObject().put("t", "error").put("m", text).toString()

    /** A client action, already parsed. */
    sealed interface ClientAction {
        data class Join(val name: String) : ClientAction
        data class Cut(val index: Int) : ClientAction
        data class Play(val cards: List<Card>) : ClientAction
        data object Draw : ClientAction
        data object NextRound : ClientAction
    }

    fun decodeAction(line: String): ClientAction? {
        val o = runCatching { JSONObject(line) }.getOrNull() ?: return null
        return when (o.optString("t")) {
            "join" -> ClientAction.Join(o.optString("n", "Player"))
            "cut" -> ClientAction.Cut(o.optInt("i"))
            "play" -> ClientAction.Play(cardsFromJson(o.optJSONArray("c")))
            "draw" -> ClientAction.Draw
            "next" -> ClientAction.NextRound
            else -> null
        }
    }
}
