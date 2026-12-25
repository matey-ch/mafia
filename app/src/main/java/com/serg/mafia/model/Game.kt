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
    BUTTERFLY_RED_MARK("intro_butterfly_red", "intro_active_q", FiimRules.OTHER_ROLES_SECONDS),
    BUTTERFLY_BLACK_MARK("intro_butterfly_black", "intro_active_q", FiimRules.OTHER_ROLES_SECONDS),
    BUTTERFLY_MAFIA_MARK("intro_butterfly_mafia", "intro_active_q", FiimRules.OTHER_ROLES_SECONDS),
    MAFIA_INTRO("intro_mafia", "intro_mafia_q", FiimRules.MAFIA_TALK_SECONDS),
    DON_MARK("intro_don", "intro_active_q", FiimRules.OTHER_ROLES_SECONDS),
    SHERIFF_MARK("intro_sheriff", "intro_sheriff_q", FiimRules.OTHER_ROLES_SECONDS),
    DOCTOR_MARK("intro_doctor", "intro_active_q", FiimRules.OTHER_ROLES_SECONDS),
    AVENGER_MARK("intro_avenger", "intro_active_q", FiimRules.OTHER_ROLES_SECONDS),
    FREE_SEATING("free_seating_title", "free_seating_q", FiimRules.FREE_SEATING_SECONDS),
}

enum class NightStepRole(val titleKey: String, val promptKey: String, val timerSeconds: Int) {
    BUTTERFLY_RED("step_butterfly_red", "step_butterfly_q", FiimRules.OTHER_ROLES_SECONDS),
    BUTTERFLY_BLACK("step_butterfly_black", "step_butterfly_q", FiimRules.OTHER_ROLES_SECONDS),
    BUTTERFLY_MAFIA("step_butterfly_mafia", "step_butterfly_q", FiimRules.OTHER_ROLES_SECONDS),
    MAFIA_SHOOT("step_mafia", "step_mafia_q", FiimRules.MAFIA_TALK_SECONDS),
    DON_CHECK("step_don", "step_don_q", FiimRules.OTHER_ROLES_SECONDS),
    SHERIFF_CHECK("step_sheriff", "step_sheriff_q", FiimRules.OTHER_ROLES_SECONDS),
    DOCTOR_HEAL("step_doctor", "step_doctor_q", FiimRules.OTHER_ROLES_SECONDS),
    AVENGER_KILL("step_avenger", "step_avenger_q", FiimRules.OTHER_ROLES_SECONDS),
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
    /** Якщо всі мафії та дон померли, метелик-мафіозі стає мафією. */
    val promotedToMafia: Boolean = false,
) : java.io.Serializable {
    val isActingMafia: Boolean
        get() = role == Role.MAFIA || role == Role.DON || promotedToMafia

    val isActingButterfly: Boolean
        get() = role.isButterfly && !promotedToMafia

    val countsAsRedInBalance: Boolean
        get() = role.faction == Faction.RED

    val countsAsBlackInBalance: Boolean
        get() = isActingMafia
}

data class SingleNightAction(
    val targetId: Int? = null,
    val skipped: Boolean = false,
    val air: Boolean = false,
) : java.io.Serializable {
    val hasChoice: Boolean get() = targetId != null || skipped || air
}

data class NightActions(
    val butterflyRedTarget: Int? = null,
    val butterflyRedSkipped: Boolean = false,
    val butterflyRedAir: Boolean = false,
    val butterflyBlackTarget: Int? = null,
    val butterflyBlackSkipped: Boolean = false,
    val butterflyBlackAir: Boolean = false,
    val butterflyMafiaTarget: Int? = null,
    val butterflyMafiaSkipped: Boolean = false,
    val butterflyMafiaAir: Boolean = false,
    val mafiaTarget: Int? = null,
    val mafiaMissed: Boolean = false,
    val mafiaAir: Boolean = false,
    val donCheck: Int? = null,
    val donSkipped: Boolean = false,
    val donAir: Boolean = false,
    val sheriffCheck: Int? = null,
    val sheriffSkipped: Boolean = false,
    val sheriffAir: Boolean = false,
    val doctorTarget: Int? = null,
    val doctorSkipped: Boolean = false,
    val doctorAir: Boolean = false,
    val avengerTarget: Int? = null,
    val avengerSkipped: Boolean = false,
    val avengerAir: Boolean = false,
) : java.io.Serializable {
    fun actionFor(step: NightStepRole): SingleNightAction = when (step) {
        NightStepRole.BUTTERFLY_RED -> SingleNightAction(butterflyRedTarget, butterflyRedSkipped, butterflyRedAir)
        NightStepRole.BUTTERFLY_BLACK -> SingleNightAction(butterflyBlackTarget, butterflyBlackSkipped, butterflyBlackAir)
        NightStepRole.BUTTERFLY_MAFIA -> SingleNightAction(butterflyMafiaTarget, butterflyMafiaSkipped, butterflyMafiaAir)
        NightStepRole.MAFIA_SHOOT -> SingleNightAction(mafiaTarget, mafiaMissed, mafiaAir)
        NightStepRole.DON_CHECK -> SingleNightAction(donCheck, donSkipped, donAir)
        NightStepRole.SHERIFF_CHECK -> SingleNightAction(sheriffCheck, sheriffSkipped, sheriffAir)
        NightStepRole.DOCTOR_HEAL -> SingleNightAction(doctorTarget, doctorSkipped, doctorAir)
        NightStepRole.AVENGER_KILL -> SingleNightAction(avengerTarget, avengerSkipped, avengerAir)
        NightStepRole.FREE_SEATING -> SingleNightAction()
    }
}

data class NightOutcome(
    val killedIds: List<Int> = emptyList(),
    val healedId: Int? = null,
    val sheriffResult: Pair<Int, Faction>? = null,
    val donFoundSheriff: Boolean = false,
    val blockedIds: Set<Int> = emptySet(),
) : java.io.Serializable {
    val killedId: Int? get() = killedIds.firstOrNull()
}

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

    /** Індекс кроку в `nightSteps`. */
    val nightStepIndex: Int = 0,
    val night: NightActions = NightActions(),
    val lastNight: NightOutcome = NightOutcome(),

    /** Найкращий хід (тільки класичний режим, 2-га ніч, §4.5.9 / §8.2). */
    val bestMovePlayerId: Int? = null,
    val bestMovePicks: List<Int> = emptyList(),

    /** Нічийна серія (§7.7): 3 ночі поспіль без зміни кількості гравців. */
    val idleNightCount: Int = 0,
    val nightStartAliveCount: Int = FiimRules.PLAYER_COUNT,

    /** Черга останніх слів (роль НЕ розкривається). */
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
    val aliveBlack: List<Player> get() = players.filter { it.alive && it.isActingMafia }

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

    val firstNightSteps: List<FirstNightStep>
        get() = if (!setup.nonClassic) {
            listOf(
                FirstNightStep.MAFIA_INTRO,
                FirstNightStep.SHERIFF_MARK,
                FirstNightStep.FREE_SEATING,
            )
        } else {
            buildList {
                if (players.any { it.role == Role.BUTTERFLY_RED }) add(FirstNightStep.BUTTERFLY_RED_MARK)
                if (players.any { it.role == Role.BUTTERFLY_BLACK }) add(FirstNightStep.BUTTERFLY_BLACK_MARK)
                if (players.any { it.role == Role.BUTTERFLY_MAFIA }) add(FirstNightStep.BUTTERFLY_MAFIA_MARK)
                add(FirstNightStep.MAFIA_INTRO)
                if (players.any { it.role == Role.DON } && setup.hasDonCheck) add(FirstNightStep.DON_MARK)
                if (players.any { it.role == Role.SHERIFF }) add(FirstNightStep.SHERIFF_MARK)
                if (players.any { it.role == Role.DOCTOR }) add(FirstNightStep.DOCTOR_MARK)
                if (players.any { it.role == Role.AVENGER }) add(FirstNightStep.AVENGER_MARK)
                add(FirstNightStep.FREE_SEATING)
            }
        }

    val nightSteps: List<NightStepRole>
        get() = if (!setup.nonClassic) {
            listOf(
                NightStepRole.MAFIA_SHOOT,
                NightStepRole.DON_CHECK,
                NightStepRole.SHERIFF_CHECK,
                NightStepRole.FREE_SEATING,
            )
        } else {
            buildList {
                if (players.any { it.role == Role.BUTTERFLY_RED }) add(NightStepRole.BUTTERFLY_RED)
                if (players.any { it.role == Role.BUTTERFLY_BLACK }) add(NightStepRole.BUTTERFLY_BLACK)
                if (players.any { it.role == Role.BUTTERFLY_MAFIA }) add(NightStepRole.BUTTERFLY_MAFIA)
                add(NightStepRole.MAFIA_SHOOT)
                if (players.any { it.role == Role.DON } && setup.hasDonCheck) add(NightStepRole.DON_CHECK)
                if (players.any { it.role == Role.SHERIFF }) add(NightStepRole.SHERIFF_CHECK)
                if (players.any { it.role == Role.DOCTOR }) add(NightStepRole.DOCTOR_HEAL)
                if (players.any { it.role == Role.AVENGER }) add(NightStepRole.AVENGER_KILL)
                add(NightStepRole.FREE_SEATING)
            }
        }

    /**
     * Симетричне обчислення заблокованих гравців від живих не-промотованих метеликів:
     * якщо метелик обрав іншого метелика, дія останнього скасовується (незалежно від порядку!).
     */
    fun computeButterflyBlocks(): Pair<Set<Int>, Set<Int>> {
        val aliveButterflies = players.filter { it.alive && it.isActingButterfly }
        if (aliveButterflies.isEmpty()) return emptySet<Int>() to emptySet()
        val bfIds = aliveButterflies.map { it.id }.toSet()
        val rawTargets = LinkedHashMap<Int, Int>()
        aliveButterflies.forEach { b ->
            val target = when (b.role) {
                Role.BUTTERFLY_RED -> if (!night.butterflyRedSkipped && !night.butterflyRedAir) night.butterflyRedTarget else null
                Role.BUTTERFLY_BLACK -> if (!night.butterflyBlackSkipped && !night.butterflyBlackAir) night.butterflyBlackTarget else null
                Role.BUTTERFLY_MAFIA -> if (!night.butterflyMafiaSkipped && !night.butterflyMafiaAir) night.butterflyMafiaTarget else null
                else -> null
            }
            if (target != null) rawTargets[b.id] = target
        }
        val blockedButterflies = rawTargets.values.filter { it in bfIds }.toSet()
        val effectiveBlocked = rawTargets
            .filterKeys { actorId -> actorId !in blockedButterflies }
            .values
            .toSet()
        return blockedButterflies to effectiveBlocked
    }

    /** Чи заблоковано даний крок метеликом (для самих метеликів завжди false, щоб не видавати!). */
    fun isStepBlocked(step: NightStepRole): Boolean {
        if (step == NightStepRole.BUTTERFLY_RED ||
            step == NightStepRole.BUTTERFLY_BLACK ||
            step == NightStepRole.BUTTERFLY_MAFIA ||
            step == NightStepRole.FREE_SEATING
        ) return false
        val (_, effectiveBlocked) = computeButterflyBlocks()
        return when (step) {
            NightStepRole.MAFIA_SHOOT -> aliveBlack.isNotEmpty() && aliveBlack.all { it.id in effectiveBlocked }
            NightStepRole.DON_CHECK -> aliveHolders(Role.DON).any { it.id in effectiveBlocked }
            NightStepRole.SHERIFF_CHECK -> aliveHolders(Role.SHERIFF).any { it.id in effectiveBlocked }
            NightStepRole.DOCTOR_HEAL -> aliveHolders(Role.DOCTOR).any { it.id in effectiveBlocked }
            NightStepRole.AVENGER_KILL -> aliveHolders(Role.AVENGER).any { it.id in effectiveBlocked }
            else -> false
        }
    }

    /** Черга денних промов: починається з обчисленого першого мовця дня (§4.3.2 або випадковий режим). */
    fun speechQueue(): List<Player> {
        if (players.isEmpty()) return emptyList()
        val start = if (lastDayFirstSpeakerId == null) {
            0
        } else {
            val idx = players.indexOfFirst { it.id == lastDayFirstSpeakerId }
            if (idx >= 0) idx else 0
        }
        val ordered = players.drop(start) + players.take(start)
        return ordered.filter { it.alive && it.id !in spokenIds }
    }

    /** Чи вгадано чорних у найкращому ході (для підрахунку бонусу §8.2.4). */
    val bestMoveBlackHits: Int
        get() = bestMovePicks.count { id -> playerOrNull(id)?.role?.isBlack == true }

    /** Бонус за найкращий хід (§8.2.4): тільки класика і тільки червоний гравець або шериф. */
    val bestMoveBonus: Double
        get() {
            if (setup.nonClassic) return 0.0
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
