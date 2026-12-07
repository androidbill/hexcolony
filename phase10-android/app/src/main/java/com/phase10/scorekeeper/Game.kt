package com.phase10.scorekeeper

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

const val PHASE_COUNT = 10

val STANDARD_PHASES = listOf(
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

/** One hand: points each player was left holding, who completed their phase, who was skipped. */
data class Round(val points: Map<Long, Int>, val completed: Set<Long>, val skipped: Set<Long> = emptySet())

data class Result(val name: String, val phases: Int, val score: Int)
data class HistoryEntry(val time: Long, val results: List<Result>, val winners: List<String>, val rounds: Int)

data class Settings(
    val followSystem: Boolean = false,
    val sound: Boolean = true,
    val haptics: Boolean = true,
    val keepAwake: Boolean = true,
)

data class Game(
    val players: List<Player> = emptyList(),
    val rounds: List<Round> = emptyList(),
    /** Manual phase corrections per player, added to the phases counted from rounds. */
    val phaseOffset: Map<Long, Int> = emptyMap(),
    /** The ten phase descriptions (editable for house rules / variants). */
    val phases: List<String> = STANDARD_PHASES,
    val dealerOffset: Int = 0,
    /** True once this finished game has been written to the stats history. */
    val recorded: Boolean = false,
) {
    fun phasesDone(id: Long): Int =
        (rounds.count { id in it.completed } + (phaseOffset[id] ?: 0)).coerceIn(0, PHASE_COUNT)

    fun rename(id: Long, name: String): Game = copy(players = players.map { if (it.id == id) it.copy(name = name) else it })

    /** Force a player's current phase (1..10) without touching round history. */
    fun withPhase(id: Long, phase: Int): Game {
        val counted = rounds.count { id in it.completed }
        return copy(phaseOffset = phaseOffset + (id to (phase.coerceIn(1, PHASE_COUNT) - 1 - counted)))
    }

    fun currentPhase(id: Long): Int = (phasesDone(id) + 1).coerceAtMost(PHASE_COUNT)
    fun finished(id: Long): Boolean = phasesDone(id) >= PHASE_COUNT
    fun score(id: Long): Int = rounds.sumOf { it.points[id] ?: 0 }
    fun scoreAfter(id: Long, roundCount: Int): Int = rounds.take(roundCount).sumOf { it.points[id] ?: 0 }

    val isOver: Boolean get() = players.any { finished(it.id) }

    fun dealer(): Player? =
        if (players.isEmpty()) null else players[(dealerOffset + rounds.size).mod(players.size)]

    fun withDealer(id: Long): Game {
        val idx = players.indexOfFirst { it.id == id }
        if (idx < 0) return this
        return copy(dealerOffset = (idx - rounds.size).mod(players.size))
    }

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

    /** Same players and phase list, fresh scores; the dealer rotates on. */
    fun rematch(): Game = Game(players = players, phases = phases, dealerOffset = (dealerOffset + rounds.size + 1).mod(maxOf(players.size, 1)))

    fun summary(): HistoryEntry = HistoryEntry(
        System.currentTimeMillis(),
        standings().map { Result(it.name, phasesDone(it.id), score(it.id)) },
        winners().map { it.name },
        rounds.size,
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("players", JSONArray().apply { players.forEach { put(JSONObject().put("id", it.id).put("name", it.name)) } })
        put("offsets", JSONObject().apply { phaseOffset.forEach { (k, v) -> put(k.toString(), v) } })
        put("phases", JSONArray(phases))
        put("dealerOffset", dealerOffset)
        put("recorded", recorded)
        put("rounds", JSONArray().apply {
            rounds.forEach { r ->
                put(JSONObject().apply {
                    put("points", JSONObject().apply { r.points.forEach { (k, v) -> put(k.toString(), v) } })
                    put("completed", JSONArray(r.completed.toList()))
                    put("skipped", JSONArray(r.skipped.toList()))
                })
            }
        })
    }

    companion object {
        private fun JSONArray?.longs(): Set<Long> =
            if (this == null) emptySet() else (0 until length()).map { getLong(it) }.toSet()

        fun fromJson(o: JSONObject): Game {
            val ps = o.getJSONArray("players")
            val players = (0 until ps.length()).map {
                val p = ps.getJSONObject(it)
                Player(p.getLong("id"), p.getString("name"))
            }
            val rs = o.getJSONArray("rounds")
            val rounds = (0 until rs.length()).map {
                val r = rs.getJSONObject(it)
                val pts = r.getJSONObject("points")
                Round(
                    pts.keys().asSequence().associate { k -> k.toLong() to pts.getInt(k) },
                    r.optJSONArray("completed").longs(),
                    r.optJSONArray("skipped").longs(),
                )
            }
            val off = o.optJSONObject("offsets")
            val offsets = off?.keys()?.asSequence()?.associate { k -> k.toLong() to off.getInt(k) } ?: emptyMap()
            val pa = o.optJSONArray("phases")
            val phases = if (pa != null && pa.length() == PHASE_COUNT) (0 until PHASE_COUNT).map { pa.getString(it) } else STANDARD_PHASES
            return Game(players, rounds, offsets, phases, o.optInt("dealerOffset", 0), o.optBoolean("recorded", false))
        }
    }
}

private fun HistoryEntry.toJson() = JSONObject().apply {
    put("time", time); put("rounds", rounds); put("winners", JSONArray(winners))
    put("results", JSONArray().apply { results.forEach { put(JSONObject().put("name", it.name).put("phases", it.phases).put("score", it.score)) } })
}

private fun historyFromJson(o: JSONObject): HistoryEntry {
    val rs = o.getJSONArray("results"); val ws = o.getJSONArray("winners")
    return HistoryEntry(
        o.getLong("time"),
        (0 until rs.length()).map { rs.getJSONObject(it).let { r -> Result(r.getString("name"), r.getInt("phases"), r.getInt("score")) } },
        (0 until ws.length()).map { ws.getString(it) },
        o.getInt("rounds"),
    )
}

private fun historyToJson(h: List<HistoryEntry>) = JSONArray().apply { h.forEach { put(it.toJson()) } }
private fun historyFromJson(a: JSONArray) = (0 until a.length()).map { historyFromJson(a.getJSONObject(it)) }

class Store(context: Context) {
    private val prefs = context.getSharedPreferences("phase10", Context.MODE_PRIVATE)

    fun load(): Game = try {
        prefs.getString("game", null)?.let { Game.fromJson(JSONObject(it)) } ?: Game()
    } catch (e: Exception) { Game() }

    fun save(game: Game) { prefs.edit().putString("game", game.toJson().toString()).apply() }

    fun loadTheme(): Int = prefs.getInt("theme", 1).coerceIn(0, THEMES.size - 1)
    fun saveTheme(i: Int) { prefs.edit().putInt("theme", i).apply() }

    fun loadSettings() = Settings(
        prefs.getBoolean("followSystem", false), prefs.getBoolean("sound", true),
        prefs.getBoolean("haptics", true), prefs.getBoolean("keepAwake", true),
    )
    fun saveSettings(s: Settings) {
        prefs.edit().putBoolean("followSystem", s.followSystem).putBoolean("sound", s.sound)
            .putBoolean("haptics", s.haptics).putBoolean("keepAwake", s.keepAwake).apply()
    }

    fun loadHistory(): List<HistoryEntry> = try {
        historyFromJson(JSONArray(prefs.getString("history", "[]")))
    } catch (e: Exception) { emptyList() }
    fun saveHistory(h: List<HistoryEntry>) { prefs.edit().putString("history", historyToJson(h).toString()).apply() }

    companion object {
        fun backupJson(game: Game, history: List<HistoryEntry>): String =
            JSONObject().put("app", "phase10").put("game", game.toJson()).put("history", historyToJson(history)).toString(2)

        fun parseBackup(text: String): Pair<Game, List<HistoryEntry>>? = try {
            val o = JSONObject(text)
            if (o.optString("app") != "phase10") null
            else Game.fromJson(o.getJSONObject("game")) to historyFromJson(o.getJSONArray("history"))
        } catch (e: Exception) { null }
    }
}
