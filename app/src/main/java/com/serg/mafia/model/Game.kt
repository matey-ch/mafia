package com.serg.mafia.model

enum class Phase {
    SETUP,          // екран підготовки столу (10 гравців)
    DEAL,           // роздача карт по черзі
    FIRST_NIGHT,    // перша ніч: договірка (60 с) → шериф (10 с) → вільна посадка (30 с)
    DAY,            // денне обговорення (60 с; при 3 фолах пропуск / 30 с при 3–4 гравцях)
    VOTE,           // голосування у порядку виставлення
    REVOTE_SPEECH,  // перестрілка: промови по 30 с
    RAISE_VOTE,     // голосування за підйом усіх кандидатів у повторній нічиїй
    NIGHT,          // 2-га і наступні ночі: стрільба → дон (10 с) → шериф (10 с)
    BEST_MOVE,      // найкращий хід першого вбитого в 2-гу ніч (20 с, до 3 номерів)
    MORNING,        // ранок: оголошення результату ночі
    LAST_SPEECH,    // останнє слово (60 с, роль НЕ розкривається)
    GAME_OVER,      // фінал гри (перемога команди або нічия)
}

enum class FirstNightStep(val titleKey: String, val promptKey: String, val timerSeconds: Int) {
    MAFIA_INTRO("intro_mafia", "intro_mafia_q", FiimRules.MAFIA_INTRO_SECONDS),
    SHERIFF_MARK("intro_sheriff", "intro_sheriff_q", FiimRules.SHERIFF_INTRO_SECONDS),
    FREE_SEATING("free_seating_title", "free_seating_q", FiimRules.FREE_SEATING_SECONDS),
}

enum class NightStepRole(val titleKey: String, val promptKey: String, val timerSeconds: Int) {
    MAFIA_SHOOT("step_mafia", "step_mafia_q", FiimRules.NIGHT_SHOOT_SECONDS),
    DON_CHECK("step_don", "step_don_q", FiimRules.DON_CHECK_SECONDS),
    SHERIFF_CHECK("step_sheriff", "step_sheriff_q", FiimRules.SHERIFF_CHECK_SECONDS),
    FREE_SEATING("free_seating_title", "free_seating_q", FiimRules.FREE_SEATING_SECONDS),
}

enum class AfterLastSpeech {
    START_DAY,
    BEGIN_NIGHT,
    GAME_OVER,
}

data class Nomination(val byId: Int, val targetId: Int) : java.io.Serializable

data class Player(
    val id: Int,
    val name: String,
    val role: Role,
    val alive: Boolean = true,
    val fouls: Int = 0,
    /** Третій фол забирає одну найближчу хвилину (або дає 30 с при 3–4 гравцях). */
    val speechSkipPending: Boolean = false,
    val deathReasonKey: String? = null,
    val deathDay: Int = 0,
) : java.io.Serializable

data class NightActions(
    val mafiaTarget: Int? = null,
    val mafiaMissed: Boolean = false,
    val mafiaAir: Boolean = false,
    val donCheck: Int? = null,
    val donSkipped: Boolean = false,
    val donAir: Boolean = false,
    val sheriffCheck: Int? = null,
    val sheriffSkipped: Boolean = false,
    val sheriffAir: Boolean = false,
) : java.io.Serializable

data class NightOutcome(
    val killedId: Int? = null,
    val sheriffResult: Pair<Int, Faction>? = null,
    val donFoundSheriff: Boolean = false,
) : java.io.Serializable

/** Запис журналу: ключ перекладу та підстановки. */
data class LogEntry(val key: String, val args: List<Any> = emptyList()) : java.io.Serializable

data class GameState(
    val setup: Setup = Setup(),
    val players: List<Player> = emptyList(),
    val phase: Phase = Phase.SETUP,
    val dayNumber: Int = 0,
    val nightNumber: Int = 0,

    /** Унікальний ID поточної партії для збереження/оновлення в історії. */
    val currentGameId: String = "",
    val currentGameStartedMs: Long = 0L,

    val dealIndex: Int = 0,
    val firstNightStepIndex: Int = 0,

    val speakerId: Int? = null,
    val spokenIds: List<Int> = emptyList(),
    /** Фактичний перший мовець поточного та попереднього дня (§4.3.2). */
    val lastDayFirstSpeakerId: Int? = null,
    val prevDayFirstSpeakerId: Int? = null,
    /** Поточний мовець має 30 с (3 фоли при 3–4 живих гравцях). */
    val currentSpeakerReduced: Boolean = false,
    /** Поточний мовець пропускає хвилину через 3 фоли, але може виставити гравця (§6.4). */
    val currentSpeakerSkippedForFoul: Boolean = false,
    /** Хто в поточному колі витратив 3-фольний штраф на промову (для коректного «Назад»). */
    val foulPenaltyUsedIds: List<Int> = emptyList(),

    /** Виставлення поточного дня — строго у порядку оголошення (§4.4.4). */
    val nominations: List<Nomination> = emptyList(),

    /** Голосування і перестрілка. */
    val voteCandidates: List<Int> = emptyList(),
    val votes: Map<Int, Int> = emptyMap(),
    val previousTieSet: List<Int> = emptyList(),
    val revoteSpeechIndex: Int = 0,
    val raiseVotesFor: Int = 0,

    /** Кількість найближчих голосувань, які пропускаються через вилучення (§7.1–7.2). */
    val skipVotesRemaining: Int = 0,
    val voteOutcomeDecidedToday: Boolean = false,
    /** Кількість вибулих гравців до завершення 2-ї ночі (для права на найкращий хід, §7.10). */
    val removedBeforeNight2: Int = 0,

    /** Ніч 2+: 0 = MAFIA_SHOOT, 1 = DON_CHECK, 2 = SHERIFF_CHECK. */
    val nightStepIndex: Int = 0,
    val night: NightActions = NightActions(),
    val lastNight: NightOutcome = NightOutcome(),

    /** Найкращий хід (тільки 2-га ніч, §4.5.9 / §8.2). */
    val bestMovePlayerId: Int? = null,
    val bestMovePicks: List<Int> = emptyList(),

    /** Нічийна серія (§7.7): 3 ночі поспіль без зміни кількості гравців. */
    val idleNightCount: Int = 0,
    val nightStartAliveCount: Int = FiimRules.PLAYER_COUNT,

    /** Черга останніх слів (60 с, роль НЕ розкривається). */
    val lastSpeechQueue: List<Int> = emptyList(),
    val lastSpeechIndex: Int = 0,
    val afterLastSpeech: AfterLastSpeech? = null,
    val lastSpeechSourcePhase: Phase? = null,
    val lastVotedOutIds: List<Int> = emptyList(),

    val log: List<LogEntry> = emptyList(),
    val winner: Faction? = null,
    val isDraw: Boolean = false,
    val ppkReason: Boolean = false,
) : java.io.Serializable {
    val alivePlayers: List<Player> get() = players.filter { it.alive }
    val aliveBlack: List<Player> get() = players.filter { it.alive && it.role.isBlack }

    /** Кандидати поточного дня у порядку виставлення. */
    val candidates: List<Int> get() = nominations.map { it.targetId }

    fun nominatedBy(candidateId: Int): Int? =
        nominations.firstOrNull { it.targetId == candidateId }?.byId

    fun nominationOf(byId: Int): Int? =
        nominations.firstOrNull { it.byId == byId }?.targetId

    fun player(id: Int): Player = players.first { it.id == id }
    fun playerOrNull(id: Int?): Player? = id?.let { pid -> players.firstOrNull { it.id == pid } }
    fun holders(role: Role): List<Player> = players.filter { it.role == role }
    fun aliveHolders(role: Role): List<Player> = players.filter { it.role == role && it.alive }

    val firstNightSteps: List<FirstNightStep> get() = FirstNightStep.entries
    val nightSteps: List<NightStepRole> get() = NightStepRole.entries

    /** Черга денних промов: День 1 починає №1, кожен наступний — після фактичного першого мовця попереднього дня (§4.3.2). */
    fun speechQueue(): List<Player> {
        if (players.isEmpty()) return emptyList()
        val start = if (dayNumber <= 1 || lastDayFirstSpeakerId == null) {
            0
        } else {
            lastDayFirstSpeakerId % players.size
        }
        val ordered = players.drop(start) + players.take(start)
        return ordered.filter { it.alive && it.id !in spokenIds }
    }

    /** Чи вгадано чорних у найкращому ході (для підрахунку бонусу §8.2.4). */
    val bestMoveBlackHits: Int
        get() = bestMovePicks.count { id -> playerOrNull(id)?.role?.isBlack == true }

    /** Бонус за найкращий хід (§8.2.4): тільки червоний гравець або шериф. */
    val bestMoveBonus: Double
        get() {
            val victim = playerOrNull(bestMovePlayerId) ?: return 0.0
            if (victim.role.faction != Faction.RED) return 0.0
            return when (bestMoveBlackHits) {
                3 -> 0.7
                2 -> 0.5
                else -> 0.0
            }
        }
}

/** §4.4.12.4 / §7.8 / §7.11: підйом усіх гравців або 3 при 9 заборонений. */
fun isRaiseForbidden(aliveCount: Int, tiedCount: Int): Boolean =
    tiedCount >= aliveCount || (aliveCount == 9 && tiedCount == 3)

fun winnerKey(f: Faction): String = when (f) {
    Faction.RED -> "win_red"
    Faction.BLACK -> "win_black"
}
