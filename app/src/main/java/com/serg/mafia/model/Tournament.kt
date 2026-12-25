package com.serg.mafia.model

import kotlin.math.abs
import kotlin.math.round

/** Нормалізує ім'я гравця: прибирає пробіли з країв і згортає подвійні пробіли всередині. */
fun normalizePlayerName(raw: String): String = raw.trim().replace(Regex("\\s+"), " ")

/** Запис одного гравця в протоколі завершеної партії (§8). */
data class GamePlayerRecord(
    val seat: Int, // 1..10
    val name: String,
    val role: Role,
    val aliveAtEnd: Boolean,
    val fouls: Int,
    val deathReasonKey: String? = null,
    val deathDay: Int = 0,
    val removedByFoulOrDq: Boolean = false,
    /** Чи вбито в другу ігрову ніч (першу ніч відстрілу) — для §8.7 та §8.8.4. */
    val killedFirstShootingNight: Boolean = false,
    /** Винуватець ППК (§8.6.2: −1.0 бал, без дод. балів від судді). */
    val ppkOffender: Boolean = false,
    /** Додаткові бали від судді (§8.3: 0.0..1.5, крок 0.1). */
    val judgeBonus: Double = 0.0,
    /** Кількість малих штрафів (§8.4: −0.3 кожен). */
    val smallPenalties: Int = 0,
    /** Кількість великих штрафів (§8.5: −0.5 кожен). */
    val largePenalties: Int = 0,
    /** Дисциплінарний штраф (§8.1.4.5). */
    val disciplinaryPenalty: Double = 0.0,
) : java.io.Serializable

/** Повний протокол однієї завершеної партії разом із логом усіх подій. */
data class GameRecord(
    val id: String,
    val timestampMs: Long,
    val winner: Faction?, // null якщо нічия
    val isDraw: Boolean,
    val ppkReason: Boolean,
    val isNonClassic: Boolean = false,
    val bestMovePlayerName: String? = null,
    val bestMovePlayerRole: Role? = null,
    val bestMoveSeats: List<Int> = emptyList(), // 1..10
    val bestMoveBlackHits: Int = 0,
    val players: List<GamePlayerRecord>,
    val log: List<LogEntry>,
) : java.io.Serializable {
    /** Базові бали за §8.1.1–8.1.3 (у некласичному режимі бали не нараховуються). */
    fun basePoints(p: GamePlayerRecord): Double = when {
        isNonClassic -> 0.0
        isDraw -> 0.3
        winner == p.role.faction -> 1.3
        else -> 0.3
    }

    /** Бонус за найкращий хід (§8.2.4): тільки класика і тільки червоний гравець або шериф. */
    fun bestMoveBonus(p: GamePlayerRecord): Double {
        if (isNonClassic) return 0.0
        val bm = bestMovePlayerName ?: return 0.0
        if (!normalizePlayerName(bm).equals(normalizePlayerName(p.name), ignoreCase = true)) return 0.0
        if (p.role.faction != Faction.RED) return 0.0
        return when (bestMoveBlackHits) {
            3 -> 0.7
            2 -> 0.5
            else -> 0.0
        }
    }

    /** Малий штраф за нічию для всіх, хто лишився за столом (§8.1.3, §8.4.4.5.2). */
    fun drawTablePenalty(p: GamePlayerRecord): Double =
        if (!isNonClassic && isDraw && p.aliveAtEnd) 0.3 else 0.0

    /** Штраф за вилучення 4-м фолом або DQ (§8.6.1). */
    fun removalPenalty(p: GamePlayerRecord): Double =
        if (!isNonClassic && p.removedByFoulOrDq) 0.8 else 0.0

    /** Штраф за дії, що призвели до ППК (§8.6.2). */
    fun ppkPenalty(p: GamePlayerRecord): Double =
        if (!isNonClassic && p.ppkOffender) 1.0 else 0.0

    /** Сума малих і великих штрафів (§8.4–8.5). */
    fun smallLargePenalty(p: GamePlayerRecord): Double =
        if (isNonClassic) 0.0 else p.smallPenalties * 0.3 + p.largePenalties * 0.5

    /** Загальна сума штрафів за партію. */
    fun totalPenalty(p: GamePlayerRecord): Double =
        if (isNonClassic) 0.0 else {
            drawTablePenalty(p) +
                smallLargePenalty(p) +
                removalPenalty(p) +
                ppkPenalty(p) +
                p.disciplinaryPenalty
        }

    /** Дозволений бонус від судді з урахуванням §8.3.6 (нічия) і §8.6.3 (ППК). */
    fun effectiveJudgeBonus(p: GamePlayerRecord): Double {
        if (isNonClassic) return 0.0
        if (isDraw && p.aliveAtEnd) return 0.0
        if (p.ppkOffender) return 0.0
        return p.judgeBonus
    }

    /** Сума додаткових балів для тай-брейку §8.8.1 (пункти 8.2.4, 8.3, 8.4, 8.5). */
    fun extraPointsForTieBreak(p: GamePlayerRecord): Double =
        bestMoveBonus(p) +
            effectiveJudgeBonus(p) -
            smallLargePenalty(p) -
            drawTablePenalty(p)

    /** Підсумок балів за партію (без компенсаційних балів Ci, §8.7). */
    fun gameTotalWithoutComp(p: GamePlayerRecord): Double =
        if (isNonClassic) 0.0 else {
            basePoints(p) +
                bestMoveBonus(p) +
                effectiveJudgeBonus(p) -
                totalPenalty(p)
        }

    /** Загальна сума балів від судді у партії (§8.3.2: до 2.8 за замовчуванням). */
    val totalJudgeBonusAwarded: Double
        get() = players.sumOf { effectiveJudgeBonus(it) }
}

/** Рядок турнірної таблиці за офіційною системою балів ФІІМ (§8.1–8.8) — ТІЛЬКИ класичні партії. */
data class PlayerStanding(
    val name: String,
    val games: Int,
    val wins: Int,
    val losses: Int,
    val draws: Int,
    val winsAsDonOrSheriff: Int,
    val firstNightKillsAsRed: Int,
    val basePoints: Double,
    val bestMovePoints: Double,
    val judgeBonus: Double,
    val compensationPoints: Double,
    val penaltiesTotal: Double,
    val extraPointsForTieBreak: Double,
    val totalPoints: Double,
)

/** Рядок загальної статистики за ВСІ партії (класичні + некласичні). */
data class OverallPlayerStat(
    val name: String,
    val games: Int,
    val classicGames: Int,
    val nonClassicGames: Int,
    val wins: Int,
    val losses: Int,
    val draws: Int,
    val winsRed: Int,
    val winsBlack: Int,
) {
    val winRatePercent: Int
        get() = if (games == 0) 0 else round(wins * 100.0 / games).toInt()
}

/**
 * Обчислює турнірну таблицю за всіма правилами ФІІМ включно з компенсаційними
 * балами Ci (§8.7) та всіма критеріями рівності балів (§8.8.1–8.8.4).
 * Некласичні партії повністю ігноруються.
 */
fun computeStandings(history: List<GameRecord>): List<PlayerStanding> {
    data class Acc(
        var displayName: String,
        var games: Int = 0,
        var wins: Int = 0,
        var losses: Int = 0,
        var draws: Int = 0,
        var winsAsDonOrSheriff: Int = 0,
        var firstNightKillsAsRed: Int = 0,
        var firstNightKillsAsRedOnLossOrDraw: Int = 0,
        var basePoints: Double = 0.0,
        var bestMovePoints: Double = 0.0,
        var judgeBonus: Double = 0.0,
        var penaltiesTotal: Double = 0.0,
        var extraForTieBreak: Double = 0.0,
    )

    val byName = LinkedHashMap<String, Acc>()
    for (game in history) {
        if (game.isNonClassic) continue
        for (p in game.players) {
            val clean = normalizePlayerName(p.name)
            if (clean.isEmpty()) continue
            val key = clean.lowercase()
            val a = byName.getOrPut(key) { Acc(displayName = clean) }
            a.games += 1
            when {
                game.isDraw -> a.draws += 1
                game.winner == p.role.faction -> {
                    a.wins += 1
                    if (p.role == Role.DON || p.role == Role.SHERIFF) {
                        a.winsAsDonOrSheriff += 1
                    }
                }
                else -> a.losses += 1
            }
            if (p.killedFirstShootingNight && p.role.faction == Faction.RED) {
                a.firstNightKillsAsRed += 1
                if (game.isDraw || game.winner == Faction.BLACK) {
                    a.firstNightKillsAsRedOnLossOrDraw += 1
                }
            }
            a.basePoints += game.basePoints(p)
            a.bestMovePoints += game.bestMoveBonus(p)
            a.judgeBonus += game.effectiveJudgeBonus(p)
            a.penaltiesTotal += game.totalPenalty(p)
            a.extraForTieBreak += game.extraPointsForTieBreak(p)
        }
    }

    val list = byName.values.map { a ->
        // §8.7.2: Ci = i * 0.5 / B при i <= B, Ci = 0.5 при i > B; B = round(0.4 * games); при games < 4 -> 0
        val b = round(0.4 * a.games).toInt()
        val ci = if (a.games < 4 || b <= 0) {
            0.0
        } else {
            val i = a.firstNightKillsAsRed
            if (i <= b) i * 0.5 / b else 0.5
        }
        val compTotal = ci * a.firstNightKillsAsRedOnLossOrDraw
        val total = a.basePoints + a.bestMovePoints + a.judgeBonus + compTotal - a.penaltiesTotal
        PlayerStanding(
            name = a.displayName,
            games = a.games,
            wins = a.wins,
            losses = a.losses,
            draws = a.draws,
            winsAsDonOrSheriff = a.winsAsDonOrSheriff,
            firstNightKillsAsRed = a.firstNightKillsAsRed,
            basePoints = a.basePoints,
            bestMovePoints = a.bestMovePoints,
            judgeBonus = a.judgeBonus,
            compensationPoints = compTotal,
            penaltiesTotal = a.penaltiesTotal,
            extraPointsForTieBreak = a.extraForTieBreak,
            totalPoints = total,
        )
    }

    val eps = 1e-9
    return list.sortedWith { a, b ->
        when {
            abs(b.totalPoints - a.totalPoints) > eps -> b.totalPoints.compareTo(a.totalPoints)
            abs(b.extraPointsForTieBreak - a.extraPointsForTieBreak) > eps ->
                b.extraPointsForTieBreak.compareTo(a.extraPointsForTieBreak)
            b.wins != a.wins -> b.wins.compareTo(a.wins)
            b.winsAsDonOrSheriff != a.winsAsDonOrSheriff ->
                b.winsAsDonOrSheriff.compareTo(a.winsAsDonOrSheriff)
            b.firstNightKillsAsRed != a.firstNightKillsAsRed ->
                b.firstNightKillsAsRed.compareTo(a.firstNightKillsAsRed)
            else -> a.name.compareTo(b.name, ignoreCase = true)
        }
    }
}

/** Загальна статистика по всіх зіграних партіях (класичних і некласичних). */
fun computeOverallStats(history: List<GameRecord>): List<OverallPlayerStat> {
    data class Acc(
        var displayName: String,
        var games: Int = 0,
        var classic: Int = 0,
        var nonClassic: Int = 0,
        var wins: Int = 0,
        var losses: Int = 0,
        var draws: Int = 0,
        var winsRed: Int = 0,
        var winsBlack: Int = 0,
    )
    val byName = LinkedHashMap<String, Acc>()
    for (game in history) {
        for (p in game.players) {
            val clean = normalizePlayerName(p.name)
            if (clean.isEmpty()) continue
            val key = clean.lowercase()
            val a = byName.getOrPut(key) { Acc(displayName = clean) }
            a.games += 1
            if (game.isNonClassic) a.nonClassic += 1 else a.classic += 1
            when {
                game.isDraw -> a.draws += 1
                game.winner == p.role.faction -> {
                    a.wins += 1
                    if (p.role.faction == Faction.RED) a.winsRed += 1 else a.winsBlack += 1
                }
                else -> a.losses += 1
            }
        }
    }
    return byName.values.map { a ->
        OverallPlayerStat(
            name = a.displayName,
            games = a.games,
            classicGames = a.classic,
            nonClassicGames = a.nonClassic,
            wins = a.wins,
            losses = a.losses,
            draws = a.draws,
            winsRed = a.winsRed,
            winsBlack = a.winsBlack,
        )
    }.sortedWith { a, b ->
        when {
            b.wins != a.wins -> b.wins.compareTo(a.wins)
            b.winRatePercent != a.winRatePercent -> b.winRatePercent.compareTo(a.winRatePercent)
            b.games != a.games -> b.games.compareTo(a.games)
            else -> a.name.compareTo(b.name, ignoreCase = true)
        }
    }
}

fun formatPoints(value: Double): String {
    val rounded = round(value * 100.0) / 100.0
    val normalized = if (abs(rounded) < 1e-9) 0.0 else rounded
    return if (abs(normalized * 10 - round(normalized * 10)) < 1e-9) {
        String.format(java.util.Locale.US, "%.1f", normalized)
    } else {
        String.format(java.util.Locale.US, "%.2f", normalized)
    }
}
