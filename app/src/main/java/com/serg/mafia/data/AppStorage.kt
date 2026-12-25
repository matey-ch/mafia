package com.serg.mafia.data

import android.content.Context
import com.serg.mafia.model.Faction
import com.serg.mafia.model.GamePlayerRecord
import com.serg.mafia.model.GameRecord
import com.serg.mafia.model.LogEntry
import com.serg.mafia.model.Role
import org.json.JSONArray
import org.json.JSONObject

/** Інтерфейс сховища (для зручного тестування без Android Context). */
interface MafiaStore {
    fun loadRoster(): List<String>
    fun saveRoster(names: List<String>)
    fun loadHistory(): List<GameRecord>
    fun saveHistory(records: List<GameRecord>)
}

/** Локальне сховище списку гравців та історії партій у SharedPreferences (JSON). */
class PrefsMafiaStore(context: Context) : MafiaStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun loadRoster(): List<String> {
        val raw = prefs.getString(KEY_ROSTER, null) ?: return emptyList()
        return runCatching { decodeRoster(raw) }.getOrDefault(emptyList())
    }

    override fun saveRoster(names: List<String>) {
        prefs.edit().putString(KEY_ROSTER, encodeRoster(names)).apply()
    }

    override fun loadHistory(): List<GameRecord> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching { decodeHistory(raw) }.getOrDefault(emptyList())
    }

    override fun saveHistory(records: List<GameRecord>) {
        prefs.edit().putString(KEY_HISTORY, encodeHistory(records)).apply()
    }

    companion object {
        private const val PREFS_NAME = "mafia_tournament_store"
        private const val KEY_ROSTER = "roster_json"
        private const val KEY_HISTORY = "history_json"

        fun encodeRoster(names: List<String>): String = JSONArray(names).toString()

        fun decodeRoster(raw: String): List<String> {
            val arr = JSONArray(raw)
            return List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
        }

        fun encodeHistory(records: List<GameRecord>): String {
            val arr = JSONArray()
            records.forEach { arr.put(recordToJson(it)) }
            return arr.toString()
        }

        fun decodeHistory(raw: String): List<GameRecord> {
            val arr = JSONArray(raw)
            return (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let { jsonToRecord(it) }
            }
        }

        private fun recordToJson(r: GameRecord): JSONObject = JSONObject().apply {
            put("id", r.id)
            put("timestampMs", r.timestampMs)
            put("winner", r.winner?.name ?: JSONObject.NULL)
            put("isDraw", r.isDraw)
            put("ppkReason", r.ppkReason)
            put("bestMovePlayerName", r.bestMovePlayerName ?: JSONObject.NULL)
            put("bestMovePlayerRole", r.bestMovePlayerRole?.name ?: JSONObject.NULL)
            put("bestMoveSeats", JSONArray(r.bestMoveSeats))
            put("bestMoveBlackHits", r.bestMoveBlackHits)

            val playersArr = JSONArray()
            r.players.forEach { p ->
                playersArr.put(
                    JSONObject().apply {
                        put("seat", p.seat)
                        put("name", p.name)
                        put("role", p.role.name)
                        put("aliveAtEnd", p.aliveAtEnd)
                        put("fouls", p.fouls)
                        put("deathReasonKey", p.deathReasonKey ?: JSONObject.NULL)
                        put("deathDay", p.deathDay)
                        put("removedByFoulOrDq", p.removedByFoulOrDq)
                        put("killedFirstShootingNight", p.killedFirstShootingNight)
                        put("ppkOffender", p.ppkOffender)
                        put("judgeBonus", p.judgeBonus)
                        put("smallPenalties", p.smallPenalties)
                        put("largePenalties", p.largePenalties)
                        put("disciplinaryPenalty", p.disciplinaryPenalty)
                    },
                )
            }
            put("players", playersArr)

            val logArr = JSONArray()
            r.log.forEach { entry ->
                val argsArr = JSONArray()
                entry.args.forEach { a ->
                    when (a) {
                        is Int -> argsArr.put(JSONObject().put("t", "i").put("v", a))
                        is Double -> argsArr.put(JSONObject().put("t", "d").put("v", a))
                        else -> argsArr.put(JSONObject().put("t", "s").put("v", a.toString()))
                    }
                }
                logArr.put(JSONObject().put("k", entry.key).put("a", argsArr))
            }
            put("log", logArr)
        }

        private fun jsonToRecord(o: JSONObject): GameRecord? = runCatching {
            val winnerStr = if (o.isNull("winner")) null else o.optString("winner")
            val bmName = if (o.isNull("bestMovePlayerName")) null else o.optString("bestMovePlayerName")
            val bmRoleStr = if (o.isNull("bestMovePlayerRole")) null else o.optString("bestMovePlayerRole")
            val bmSeatsArr = o.optJSONArray("bestMoveSeats") ?: JSONArray()
            val bmSeats = List(bmSeatsArr.length()) { bmSeatsArr.optInt(it) }

            val pArr = o.optJSONArray("players") ?: JSONArray()
            val players = (0 until pArr.length()).mapNotNull { i ->
                val po = pArr.optJSONObject(i) ?: return@mapNotNull null
                GamePlayerRecord(
                    seat = po.getInt("seat"),
                    name = po.getString("name"),
                    role = Role.valueOf(po.getString("role")),
                    aliveAtEnd = po.optBoolean("aliveAtEnd", false),
                    fouls = po.optInt("fouls", 0),
                    deathReasonKey = if (po.isNull("deathReasonKey")) null else po.optString("deathReasonKey"),
                    deathDay = po.optInt("deathDay", 0),
                    removedByFoulOrDq = po.optBoolean("removedByFoulOrDq", false),
                    killedFirstShootingNight = po.optBoolean("killedFirstShootingNight", false),
                    ppkOffender = po.optBoolean("ppkOffender", false),
                    judgeBonus = po.optDouble("judgeBonus", 0.0),
                    smallPenalties = po.optInt("smallPenalties", 0),
                    largePenalties = po.optInt("largePenalties", 0),
                    disciplinaryPenalty = po.optDouble("disciplinaryPenalty", 0.0),
                )
            }

            val lArr = o.optJSONArray("log") ?: JSONArray()
            val log = (0 until lArr.length()).mapNotNull { i ->
                val lo = lArr.optJSONObject(i) ?: return@mapNotNull null
                val aArr = lo.optJSONArray("a") ?: JSONArray()
                val args = (0 until aArr.length()).map { j ->
                    val ao = aArr.optJSONObject(j)
                    if (ao != null) {
                        when (ao.optString("t")) {
                            "i" -> ao.optInt("v")
                            "d" -> ao.optDouble("v")
                            else -> ao.optString("v")
                        }
                    } else {
                        aArr.optString(j)
                    }
                }
                LogEntry(lo.getString("k"), args)
            }

            GameRecord(
                id = o.getString("id"),
                timestampMs = o.optLong("timestampMs", 0L),
                winner = winnerStr?.let { Faction.valueOf(it) },
                isDraw = o.optBoolean("isDraw", false),
                ppkReason = o.optBoolean("ppkReason", false),
                bestMovePlayerName = bmName,
                bestMovePlayerRole = bmRoleStr?.let { Role.valueOf(it) },
                bestMoveSeats = bmSeats,
                bestMoveBlackHits = o.optInt("bestMoveBlackHits", 0),
                players = players,
                log = log,
            )
        }.getOrNull()
    }
}
