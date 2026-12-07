package com.phase10.scorekeeper

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

val PHASES = listOf(
    "2 sets of 3",
    "1 set of 3 + 1 run of 4",
    "1 set of 4 + 1 run of 4",
    "1 run of 7",
    "1 run of 8",
    "1 run of 9",
    "2 sets of 4",
    "7 cards of one color",
    "1 set of 5 + 1 set of 2",
    "1 set of 5 + 1 set of 3",
)

data class Player(val id: Long, val name: String)

/** One hand: points each player was left holding, and who completed their phase. */
data class Round(val points: Map<Long, Int>, val completed: Set<Long>)

data class Game(
    val players: List<Player> = emptyList(),
    val rounds: List<Round> = emptyList(),
    /** Manual phase corrections per player, added to the phases counted from rounds. */
    val phaseOffset: Map<Long, Int> = emptyMap(),
) {
    /** Phases finished by this player (0..10). Everything is derived from the round log, so undo is trivial. */
    fun phasesDone(id: Long): Int =
        (rounds.count { id in it.completed } + (phaseOffset[id] ?: 0)).coerceIn(0, PHASES.size)

    fun rename(id: Long, name: String): Game = copy(players = players.map { if (it.id == id) it.copy(name = name) else it })

    /** Force a player's current phase (1..10) without touching round history. */
    fun withPhase(id: Long, phase: Int): Game {
        val counted = rounds.count { id in it.completed }
        return copy(phaseOffset = phaseOffset + (id to (phase.coerceIn(1, PHASES.size) - 1 - counted)))
    }

    /** Phase the player is currently trying to make (1..10), or 10 if they are done. */
    fun currentPhase(id: Long): Int = (phasesDone(id) + 1).coerceAtMost(PHASES.size)

    fun finished(id: Long): Boolean = phasesDone(id) >= PHASES.size

    fun score(id: Long): Int = rounds.sumOf { it.points[id] ?: 0 }

    val isOver: Boolean get() = players.any { finished(it.id) }

    /** Furthest phase first, then lowest score. */
    fun standings(): List<Player> =
        players.sortedWith(compareByDescending<Player> { phasesDone(it.id) }.thenBy { score(it.id) })

    /** Among players who finished phase 10, the lowest score wins (ties share the win). */
    fun winners(): List<Player> {
        val done = players.filter { finished(it.id) }
        if (done.isEmpty()) return emptyList()
        val best = done.minOf { score(it.id) }
        return done.filter { score(it.id) == best }
    }

    fun toJson(): String = JSONObject().apply {
        put("players", JSONArray().apply {
            players.forEach { put(JSONObject().put("id", it.id).put("name", it.name)) }
        })
        put("offsets", JSONObject().apply { phaseOffset.forEach { (k, v) -> put(k.toString(), v) } })
        put("rounds", JSONArray().apply {
            rounds.forEach { r ->
                put(JSONObject().apply {
                    put("points", JSONObject().apply { r.points.forEach { (k, v) -> put(k.toString(), v) } })
                    put("completed", JSONArray().apply { r.completed.forEach { put(it) } })
                })
            }
        })
    }.toString()

    companion object {
        fun fromJson(s: String?): Game {
            if (s.isNullOrBlank()) return Game()
            return try {
                val o = JSONObject(s)
                val ps = o.getJSONArray("players")
                val players = (0 until ps.length()).map {
                    val p = ps.getJSONObject(it)
                    Player(p.getLong("id"), p.getString("name"))
                }
                val rs = o.getJSONArray("rounds")
                val rounds = (0 until rs.length()).map {
                    val r = rs.getJSONObject(it)
                    val pts = r.getJSONObject("points")
                    val comp = r.getJSONArray("completed")
                    Round(
                        pts.keys().asSequence().associate { k -> k.toLong() to pts.getInt(k) },
                        (0 until comp.length()).map { i -> comp.getLong(i) }.toSet(),
                    )
                }
                val off = o.optJSONObject("offsets")
                val offsets = off?.keys()?.asSequence()?.associate { k -> k.toLong() to off.getInt(k) } ?: emptyMap()
                Game(players, rounds, offsets)
            } catch (e: Exception) {
                Game()
            }
        }
    }
}

class Store(context: Context) {
    private val prefs = context.getSharedPreferences("phase10", Context.MODE_PRIVATE)
    fun load(): Game = Game.fromJson(prefs.getString("game", null))
    fun loadTheme(): Int = prefs.getInt("theme", 1).coerceIn(0, THEMES.size - 1)
    fun saveTheme(i: Int) { prefs.edit().putInt("theme", i).apply() }
    fun save(game: Game) {
        prefs.edit().putString("game", game.toJson()).apply()
    }
}
