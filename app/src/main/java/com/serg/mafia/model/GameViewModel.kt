package com.serg.mafia.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel

/**
 * Повна логіка ведучого за офіційними правилами ФІІМ (редакція від 1 лютого 2026 р.).
 * 10 гравців (6 мирних, 1 шериф, 2 мафії, 1 дон).
 */
class GameViewModel(
    private val savedStateHandle: SavedStateHandle? = null,
) : ViewModel() {

    private val _s = mutableStateOf(savedStateHandle?.get<GameState>(KEY_STATE) ?: GameState())
    var s: GameState
        get() = _s.value
        private set(value) {
            _s.value = value
            savedStateHandle?.set(KEY_STATE, value)
        }

    init {
        savedStateHandle?.set(KEY_STATE, s)
    }

    companion object {
        const val KEY_STATE = "mafia_fiim_game_state"
    }

    var defaultNamePattern: String = "Player %d"

    private fun defaultName(n: Int): String = String.format(defaultNamePattern, n)

    fun setLang(code: String, namePattern: String) {
        defaultNamePattern = namePattern
        val renamedDefaults = s.setup.names.mapIndexed { i, name ->
            if (isDefaultName(name)) defaultName(i + 1) else name
        }
        s = s.copy(setup = s.setup.copy(lang = code, names = renamedDefaults))
    }

    private fun isDefaultName(name: String): Boolean =
        Regex("^Гравець\\s+\\d+$").matches(name.trim())

    // ------------------------------------------------------------- налаштування
    fun renamePlayer(index: Int, name: String) {
        val names = s.setup.names.toMutableList()
        if (index in names.indices) names[index] = name
        s = s.copy(setup = s.setup.copy(names = names))
    }

    // ------------------------------------------------------------- роздача
    fun startDeal() {
        val roles = s.setup.deal()
        val players = List(FiimRules.PLAYER_COUNT) { i ->
            val name = s.setup.names.getOrNull(i).orEmpty().ifBlank { defaultName(i + 1) }
            Player(id = i, name = name, role = roles[i])
        }
        s = GameState(
            setup = s.setup,
            players = players,
            phase = Phase.DEAL,
            dealIndex = 0,
            nightNumber = 1,
            log = listOf(LogEntry("log_game_started", listOf(players.size))),
        )
    }

    fun dealNext() {
        val next = s.dealIndex + 1
        s = if (next >= s.players.size) {
            s.copy(
                phase = Phase.FIRST_NIGHT,
                firstNightStepIndex = 0,
                dealIndex = next,
                nightNumber = 1,
                log = s.log + LogEntry("log_night", listOf(1)),
            )
        } else {
            s.copy(dealIndex = next)
        }
    }

    fun dealBack() {
        if (s.dealIndex > 0) {
            s = s.copy(dealIndex = s.dealIndex - 1)
        }
    }

    // ------------------------------------------------------------- перша ніч (договірка)
    fun firstNightNext() {
        val next = s.firstNightStepIndex + 1
        s = if (next >= s.firstNightSteps.size) {
            beginDay(s.copy(nightNumber = 1))
        } else {
            s.copy(firstNightStepIndex = next)
        }
    }

    fun firstNightBack() {
        if (s.firstNightStepIndex > 0) {
            s = s.copy(firstNightStepIndex = s.firstNightStepIndex - 1)
        }
    }

    // ------------------------------------------------------------- день і промови
    private fun beginDay(base: GameState = s): GameState {
        val nextDay = base.dayNumber + 1
        val fresh = base.copy(
            phase = Phase.DAY,
            dayNumber = nextDay,
            spokenIds = emptyList(),
            speakerId = null,
            currentSpeakerReduced = false,
            currentSpeakerSkippedForFoul = false,
            foulPenaltyUsedIds = emptyList(),
            nominations = emptyList(),
            voteCandidates = emptyList(),
            votes = emptyMap(),
            previousTieSet = emptyList(),
            revoteSpeechIndex = 0,
            raiseVotesFor = 0,
            voteOutcomeDecidedToday = false,
            lastSpeechQueue = emptyList(),
            lastSpeechIndex = 0,
            afterLastSpeech = null,
            lastSpeechSourcePhase = null,
            lastVotedOutIds = emptyList(),
            log = base.log + LogEntry("log_day", listOf(nextDay)),
        )
        return advanceToNextSpeaker(fresh)
    }

    /**
     * Знаходить наступного живого мовця.
     * §6.4 / §7.6: при 3 фолах гравець втрачає хвилину (але може виставити гравця),
     * або отримує 30 секунд, якщо живих 3 чи 4.
     */
    private fun advanceToNextSpeaker(state: GameState): GameState {
        val candidate = state.speechQueue().firstOrNull()
            ?: return state.copy(
                speakerId = null,
                currentSpeakerReduced = false,
                currentSpeakerSkippedForFoul = false,
            )
        val aliveCount = state.alivePlayers.size
        return if (candidate.speechSkipPending) {
            val reduced = aliveCount in 3..4
            val logKey = if (reduced) "log_foul3_reduced" else "log_skip_speech"
            state.copy(
                players = state.players.map {
                    if (it.id == candidate.id) it.copy(speechSkipPending = false) else it
                },
                speakerId = candidate.id,
                currentSpeakerReduced = reduced,
                currentSpeakerSkippedForFoul = !reduced,
                foulPenaltyUsedIds = state.foulPenaltyUsedIds + candidate.id,
                log = state.log + LogEntry(logKey, listOf(candidate.name)),
            )
        } else {
            state.copy(
                speakerId = candidate.id,
                currentSpeakerReduced = false,
                currentSpeakerSkippedForFoul = false,
            )
        }
    }

    /** Перехід після завершення денних промов (§4.4.10, §7.1). */
    private fun finishDaySpeeches(st: GameState): GameState {
        if (st.skipVotesRemaining > 0) {
            return beginNight(
                st.copy(
                    skipVotesRemaining = st.skipVotesRemaining - 1,
                    voteOutcomeDecidedToday = true,
                    log = st.log + LogEntry("log_vote_skipped_removal"),
                ),
            )
        }
        val cands = st.candidates
        return when {
            cands.isEmpty() -> beginNight(
                st.copy(
                    voteOutcomeDecidedToday = true,
                    log = st.log + LogEntry("log_no_nominations"),
                ),
            )
            st.dayNumber == 1 && cands.size == 1 -> beginNight(
                st.copy(
                    voteOutcomeDecidedToday = true,
                    log = st.log + LogEntry("log_day1_single_nom", listOf(st.player(cands[0]).name)),
                ),
            )
            else -> st.copy(
                phase = Phase.VOTE,
                voteCandidates = cands,
                votes = cands.associateWith { 0 },
                previousTieSet = emptyList(),
                speakerId = null,
                currentSpeakerReduced = false,
                currentSpeakerSkippedForFoul = false,
            )
        }
    }

    fun finishSpeech() {
        when (s.phase) {
            Phase.DAY -> {
                val speaker = s.speakerId
                val next = if (speaker != null) {
                    advanceToNextSpeaker(s.copy(spokenIds = s.spokenIds + speaker))
                } else {
                    s
                }
                s = if (next.speakerId == null) finishDaySpeeches(next) else next
            }
            Phase.REVOTE_SPEECH -> finishRevoteSpeech()
            Phase.LAST_SPEECH -> finishLastSpeech()
            else -> Unit
        }
    }

    fun speechBack() {
        if (s.phase != Phase.DAY) return
        // Якщо поточний мовець витратив 3-фольний штраф на цьому кроці — повертаємо йому прапорець.
        var st = s
        val curr = st.speakerId
        if (curr != null && curr in st.foulPenaltyUsedIds) {
            val p = st.playerOrNull(curr)
            st = st.copy(
                players = if (p != null && p.alive && p.fouls == FiimRules.FOULS_SKIP_SPEECH) {
                    st.players.map { if (it.id == curr) it.copy(speechSkipPending = true) else it }
                } else st.players,
                foulPenaltyUsedIds = st.foulPenaltyUsedIds - curr,
            )
        }
        // Шукаємо попереднього живого мовця.
        while (st.spokenIds.isNotEmpty()) {
            val prevId = st.spokenIds.last()
            val remaining = st.spokenIds.dropLast(1)
            val prev = st.playerOrNull(prevId)
            if (prev == null || !prev.alive) {
                st = st.copy(spokenIds = remaining)
                continue
            }
            val wasUsed = prevId in st.foulPenaltyUsedIds
            val reduced = wasUsed && st.alivePlayers.size in 3..4
            val skipped = wasUsed && !reduced
            s = st.copy(
                spokenIds = remaining,
                speakerId = prevId,
                currentSpeakerReduced = reduced,
                currentSpeakerSkippedForFoul = skipped,
            )
            return
        }
        // Були на найпершому мовці дня.
        s = if (st.dayNumber == 1) {
            st.copy(
                phase = Phase.FIRST_NIGHT,
                dayNumber = 0,
                firstNightStepIndex = st.firstNightSteps.lastIndex,
                speakerId = null,
                spokenIds = emptyList(),
                foulPenaltyUsedIds = emptyList(),
                currentSpeakerReduced = false,
                currentSpeakerSkippedForFoul = false,
            )
        } else {
            st.copy(
                phase = Phase.MORNING,
                dayNumber = (st.dayNumber - 1).coerceAtLeast(0),
                speakerId = null,
                spokenIds = emptyList(),
                foulPenaltyUsedIds = emptyList(),
                currentSpeakerReduced = false,
                currentSpeakerSkippedForFoul = false,
            )
        }
    }

    // ------------------------------------------------------------- виставлення (§4.4.2–4.4.4)
    /** Кожен гравець виставляє не більше 1 кандидатури; дублікати заборонені. */
    fun nominate(byId: Int, targetId: Int) {
        if (byId == targetId) return
        val targetAlready = s.nominations.any { it.targetId == targetId && it.byId != byId }
        if (targetAlready) return
        val existingIdx = s.nominations.indexOfFirst { it.byId == byId }
        val updated = if (existingIdx >= 0) {
            if (s.nominations[existingIdx].targetId == targetId) return
            s.nominations.toMutableList().apply { set(existingIdx, Nomination(byId, targetId)) }
        } else {
            s.nominations + Nomination(byId, targetId)
        }
        s = s.copy(
            nominations = updated,
            log = s.log + LogEntry(
                "log_nominate",
                listOf(s.player(byId).name, s.player(targetId).name),
            ),
        )
    }

    fun clearNomination(byId: Int) {
        val prev = s.nominations.firstOrNull { it.byId == byId } ?: return
        s = s.copy(
            nominations = s.nominations.filterNot { it.byId == byId },
            log = s.log + LogEntry(
                "log_nomination_cleared",
                listOf(s.player(byId).name, s.player(prev.targetId).name),
            ),
        )
    }

    // ------------------------------------------------------------- голосування і перестрілка (§4.4)
    fun setVote(candidateId: Int, count: Int) {
        if (candidateId !in s.voteCandidates) return
        val max = s.alivePlayers.size
        s = s.copy(votes = s.votes + (candidateId to count.coerceIn(0, max)))
    }

    /** §4.4.8: голоси, яких бракує, автоматично йдуть в останнього виставленого. */
    fun assignRemainingVotesToLast() {
        val lastId = s.voteCandidates.lastOrNull() ?: return
        val used = s.votes.values.sum()
        val remaining = (s.alivePlayers.size - used).coerceAtLeast(0)
        if (remaining == 0) return
        val current = s.votes[lastId] ?: 0
        s = s.copy(votes = s.votes + (lastId to current + remaining))
    }

    val uncastVotes: Int
        get() = (s.alivePlayers.size - s.votes.values.sum()).coerceAtLeast(0)

    val voteLeaders: List<Int>
        get() {
            val aliveIds = s.voteCandidates.filter { s.player(it).alive }
            val max = aliveIds.maxOfOrNull { s.votes[it] ?: 0 } ?: return emptyList()
            if (max <= 0) return emptyList()
            return aliveIds.filter { (s.votes[it] ?: 0) == max }
        }

    fun submitVote() {
        if (s.phase != Phase.VOTE) return
        val leaders = voteLeaders
        if (leaders.isEmpty()) return

        if (leaders.size == 1) {
            eliminateByVote(leaders)
            return
        }

        // Нічия (2+ лідери)
        if (leaders == s.previousTieSet) {
            // Повторна нічия між тими самими кандидатами (§4.4.12.3–4.4.12.4)
            if (isRaiseForbidden(s.alivePlayers.size, leaders.size)) {
                s = beginNight(
                    s.copy(
                        voteOutcomeDecidedToday = true,
                        log = s.log + LogEntry("log_raise_forbidden"),
                    ),
                )
            } else {
                s = s.copy(
                    phase = Phase.RAISE_VOTE,
                    voteCandidates = leaders,
                    raiseVotesFor = 0,
                )
            }
        } else {
            // Перша нічия або нічия серед меншої кількості кандидатів → перестрілка (§4.4.12.1–4.4.12.2)
            s = s.copy(
                phase = Phase.REVOTE_SPEECH,
                voteCandidates = leaders,
                previousTieSet = leaders,
                revoteSpeechIndex = 0,
                speakerId = leaders.first(),
                log = s.log + LogEntry(
                    "log_revote",
                    listOf(leaders.joinToString { s.player(it).name }),
                ),
            )
        }
    }

    fun finishRevoteSpeech() {
        if (s.phase != Phase.REVOTE_SPEECH) return
        val nextIdx = s.revoteSpeechIndex + 1
        s = if (nextIdx < s.voteCandidates.size) {
            s.copy(
                revoteSpeechIndex = nextIdx,
                speakerId = s.voteCandidates[nextIdx],
            )
        } else {
            s.copy(
                phase = Phase.VOTE,
                votes = s.voteCandidates.associateWith { 0 },
                speakerId = null,
            )
        }
    }

    fun revoteBack() {
        if (s.phase != Phase.REVOTE_SPEECH) return
        if (s.revoteSpeechIndex > 0) {
            val prevIdx = s.revoteSpeechIndex - 1
            s = s.copy(
                revoteSpeechIndex = prevIdx,
                speakerId = s.voteCandidates[prevIdx],
            )
        } else {
            // Назад до голосування з усіма кандидатами дня
            s = s.copy(
                phase = Phase.VOTE,
                voteCandidates = s.candidates,
                votes = s.candidates.associateWith { 0 },
                previousTieSet = emptyList(),
                speakerId = null,
            )
        }
    }

    fun setRaiseVotesFor(count: Int) {
        s = s.copy(raiseVotesFor = count.coerceIn(0, s.alivePlayers.size))
    }

    fun submitRaiseVote() {
        if (s.phase != Phase.RAISE_VOTE) return
        val majority = s.raiseVotesFor > s.alivePlayers.size / 2
        if (majority) {
            eliminateByVote(s.voteCandidates)
        } else {
            s = beginNight(
                s.copy(
                    voteOutcomeDecidedToday = true,
                    log = s.log + LogEntry("log_raise_failed"),
                ),
            )
        }
    }

    fun raiseVoteBack() {
        if (s.phase != Phase.RAISE_VOTE) return
        s = s.copy(
            phase = Phase.VOTE,
            votes = s.voteCandidates.associateWith { 0 },
        )
    }

    fun skipVote() {
        if (s.phase != Phase.VOTE && s.phase != Phase.RAISE_VOTE) return
        s = beginNight(
            s.copy(
                voteOutcomeDecidedToday = true,
                log = s.log + LogEntry("log_vote_nobody"),
            ),
        )
    }

    fun voteBack() {
        if (s.phase != Phase.VOTE) return
        val base = s.copy(phase = Phase.DAY)
        var st = base
        while (st.spokenIds.isNotEmpty()) {
            val prevId = st.spokenIds.last()
            val remaining = st.spokenIds.dropLast(1)
            val prev = st.playerOrNull(prevId)
            if (prev == null || !prev.alive) {
                st = st.copy(spokenIds = remaining)
                continue
            }
            val wasUsed = prevId in st.foulPenaltyUsedIds
            val reduced = wasUsed && st.alivePlayers.size in 3..4
            val skipped = wasUsed && !reduced
            s = st.copy(
                spokenIds = remaining,
                speakerId = prevId,
                currentSpeakerReduced = reduced,
                currentSpeakerSkippedForFoul = skipped,
            )
            return
        }
        s = base
    }

    private fun eliminateByVote(ids: List<Int>) {
        val names = ids.joinToString { s.player(it).name }
        val st = s.copy(
            players = s.players.map {
                if (it.id in ids) {
                    it.copy(alive = false, deathReasonKey = "death_vote", deathDay = s.dayNumber)
                } else it
            },
            idleNightCount = 0,
            voteOutcomeDecidedToday = true,
            removedBeforeNight2 = if (s.dayNumber == 1) s.removedBeforeNight2 + ids.size else s.removedBeforeNight2,
            lastVotedOutIds = ids,
            log = s.log + LogEntry("log_vote_out", listOf(names)),
        )
        val (isOver, winner) = checkWinState(st)
        // §4.4.13 / §7.9: завжди 1 хвилина останнього слова (роль НЕ розкривається), навіть якщо гра завершилась!
        s = st.copy(
            phase = Phase.LAST_SPEECH,
            lastSpeechQueue = ids,
            lastSpeechIndex = 0,
            speakerId = ids.first(),
            afterLastSpeech = if (isOver) AfterLastSpeech.GAME_OVER else AfterLastSpeech.BEGIN_NIGHT,
            lastSpeechSourcePhase = Phase.VOTE,
            winner = winner,
        )
    }

    // ------------------------------------------------------------- ніч 2+ (§4.5)
    private fun beginNight(base: GameState = s): GameState {
        val nextNight = base.nightNumber + 1
        return base.copy(
            phase = Phase.NIGHT,
            nightNumber = nextNight,
            nightStepIndex = 0,
            night = NightActions(),
            lastNight = NightOutcome(),
            nightStartAliveCount = base.alivePlayers.size,
            bestMovePlayerId = null,
            bestMovePicks = emptyList(),
            lastSpeechQueue = emptyList(),
            lastSpeechIndex = 0,
            afterLastSpeech = null,
            lastSpeechSourcePhase = null,
            log = base.log + LogEntry("log_night", listOf(nextNight)),
        )
    }

    fun chooseNightTarget(step: NightStepRole, targetId: Int?) {
        val n = s.night
        s = s.copy(
            night = when (step) {
                NightStepRole.MAFIA_SHOOT -> n.copy(
                    mafiaTarget = targetId,
                    mafiaMissed = if (targetId != null) false else n.mafiaMissed,
                )
                NightStepRole.DON_CHECK -> n.copy(donCheck = targetId)
                NightStepRole.SHERIFF_CHECK -> n.copy(sheriffCheck = targetId)
            },
        )
    }

    fun setMafiaMiss(miss: Boolean) {
        s = s.copy(
            night = s.night.copy(
                mafiaMissed = miss,
                mafiaTarget = if (miss) null else s.night.mafiaTarget,
            ),
        )
    }

    fun nightNext() {
        val next = s.nightStepIndex + 1
        s = if (next >= s.nightSteps.size) resolveNight() else s.copy(nightStepIndex = next)
    }

    fun nightBack() {
        if (s.phase != Phase.NIGHT) return
        if (s.nightStepIndex > 0) {
            s = s.copy(nightStepIndex = s.nightStepIndex - 1)
            return
        }
        // Крок 0 ночі 2+ → повертаємось до останньої промови або голосування / дня
        val votedIds = s.lastVotedOutIds
        val restoredPlayers = if (votedIds.isNotEmpty()) {
            s.players.map {
                if (it.id in votedIds && it.deathReasonKey == "death_vote" && it.deathDay == s.dayNumber) {
                    it.copy(alive = true, deathReasonKey = null, deathDay = 0)
                } else it
            }
        } else s.players
        val base = s.copy(
            players = restoredPlayers,
            nightNumber = (s.nightNumber - 1).coerceAtLeast(1),
            night = NightActions(),
            lastVotedOutIds = emptyList(),
            removedBeforeNight2 = if (s.dayNumber == 1) {
                (s.removedBeforeNight2 - votedIds.size).coerceAtLeast(0)
            } else s.removedBeforeNight2,
            winner = null,
        )
        s = if (base.voteCandidates.isNotEmpty()) {
            base.copy(phase = Phase.VOTE)
        } else {
            val dayBase = base.copy(phase = Phase.DAY)
            var st = dayBase
            while (st.spokenIds.isNotEmpty()) {
                val prevId = st.spokenIds.last()
                val rem = st.spokenIds.dropLast(1)
                val prev = st.playerOrNull(prevId)
                if (prev == null || !prev.alive) {
                    st = st.copy(spokenIds = rem)
                    continue
                }
                s = st.copy(spokenIds = rem, speakerId = prevId)
                return
            }
            dayBase
        }
    }

    private fun resolveNight(): GameState {
        val n = s.night
        val killedId = if (!n.mafiaMissed && s.aliveBlack.isNotEmpty()) n.mafiaTarget else null

        val sheriffAlive = s.aliveHolders(Role.SHERIFF).firstOrNull()
        val sheriffResult = if (sheriffAlive != null && n.sheriffCheck != null) {
            val target = s.player(n.sheriffCheck)
            target.id to target.role.checksAs
        } else null

        val donAlive = s.aliveHolders(Role.DON).firstOrNull()
        val donFound = donAlive != null && n.donCheck != null &&
            s.playerOrNull(n.donCheck)?.role == Role.SHERIFF

        val players = if (killedId != null) {
            s.players.map {
                if (it.id == killedId) {
                    it.copy(alive = false, deathReasonKey = "death_night", deathDay = s.nightNumber)
                } else it
            }
        } else s.players

        val newIdleCount = if (killedId == null && players.count { it.alive } == s.nightStartAliveCount) {
            s.idleNightCount + 1
        } else {
            0
        }

        val logLine = if (killedId == null) {
            LogEntry("log_no_victims", listOf(s.nightNumber))
        } else {
            LogEntry("log_killed", listOf(s.nightNumber, s.player(killedId).name))
        }

        val updated = s.copy(
            players = players,
            lastNight = NightOutcome(
                killedId = killedId,
                sheriffResult = sheriffResult,
                donFoundSheriff = donFound,
            ),
            idleNightCount = newIdleCount,
            log = s.log + logLine,
        )

        // §7.7: 3 ночі поспіль без зміни кількості живих → нічия
        if (killedId == null && newIdleCount >= FiimRules.DRAW_IDLE_NIGHTS) {
            return updated.copy(
                phase = Phase.GAME_OVER,
                winner = null,
                isDraw = true,
                log = updated.log + LogEntry("win_draw"),
            )
        }

        val (_, winner) = checkWinState(updated)

        // §4.5.9 / §7.10: найкращий хід тільки у 2-гу ніч і якщо до цього вибуло < 2 гравців
        val eligibleBestMove = killedId != null &&
            s.nightNumber == 2 &&
            s.removedBeforeNight2 < 2

        return if (eligibleBestMove) {
            updated.copy(
                phase = Phase.BEST_MOVE,
                bestMovePlayerId = killedId,
                bestMovePicks = emptyList(),
                winner = winner,
            )
        } else {
            updated.copy(
                phase = Phase.MORNING,
                winner = winner,
            )
        }
    }

    // ------------------------------------------------------------- найкращий хід (§4.5.9, §8.2)
    fun toggleBestMovePick(playerId: Int) {
        if (s.phase != Phase.BEST_MOVE) return
        if (playerId == s.bestMovePlayerId) return
        val current = s.bestMovePicks
        val updated = when {
            playerId in current -> current - playerId
            current.size < FiimRules.BEST_MOVE_MAX_PICKS -> current + playerId
            else -> current
        }
        s = s.copy(bestMovePicks = updated)
    }

    fun finishBestMove() {
        if (s.phase != Phase.BEST_MOVE) return
        val picksText = if (s.bestMovePicks.isEmpty()) {
            "—"
        } else {
            s.bestMovePicks.sorted().joinToString { "${it + 1}" }
        }
        val line = s.bestMovePlayerId?.let { id ->
            LogEntry("log_best_move", listOf(s.player(id).name, picksText))
        }
        s = s.copy(
            phase = Phase.MORNING,
            log = if (line != null) s.log + line else s.log,
        )
    }

    fun bestMoveBack() {
        if (s.phase != Phase.BEST_MOVE) return
        reviveNightVictimAndBack()
    }

    // ------------------------------------------------------------- ранок
    fun startDay() {
        if (s.phase != Phase.MORNING) return
        val killedId = s.lastNight.killedId
        val (isOver, winner) = checkWinState(s)
        if (killedId != null) {
            s = s.copy(
                phase = Phase.LAST_SPEECH,
                lastSpeechQueue = listOf(killedId),
                lastSpeechIndex = 0,
                speakerId = killedId,
                afterLastSpeech = if (isOver) AfterLastSpeech.GAME_OVER else AfterLastSpeech.START_DAY,
                lastSpeechSourcePhase = Phase.MORNING,
                winner = winner,
            )
            return
        }
        s = if (isOver) enterGameOver(s, winner) else beginDay(s)
    }

    fun morningBack() {
        if (s.phase != Phase.MORNING) return
        if (s.bestMovePlayerId != null && s.nightNumber == 2) {
            s = s.copy(phase = Phase.BEST_MOVE)
        } else {
            reviveNightVictimAndBack()
        }
    }

    private fun reviveNightVictimAndBack() {
        val killedId = s.lastNight.killedId
        val restoredPlayers = if (killedId != null) {
            s.players.map {
                if (it.id == killedId && it.deathReasonKey == "death_night" && it.deathDay == s.nightNumber) {
                    it.copy(alive = true, deathReasonKey = null, deathDay = 0)
                } else it
            }
        } else s.players
        s = s.copy(
            players = restoredPlayers,
            phase = Phase.NIGHT,
            nightStepIndex = s.nightSteps.lastIndex,
            lastNight = NightOutcome(),
            bestMovePlayerId = null,
            bestMovePicks = emptyList(),
            winner = null,
            isDraw = false,
        )
    }

    // ------------------------------------------------------------- останнє слово (§4.4.13, §7.9)
    fun finishLastSpeech() {
        if (s.phase != Phase.LAST_SPEECH) return
        val nextIdx = s.lastSpeechIndex + 1
        if (nextIdx < s.lastSpeechQueue.size) {
            s = s.copy(
                lastSpeechIndex = nextIdx,
                speakerId = s.lastSpeechQueue[nextIdx],
            )
            return
        }
        val cleared = s.copy(
            lastSpeechQueue = emptyList(),
            lastSpeechIndex = 0,
            afterLastSpeech = null,
            lastSpeechSourcePhase = null,
            speakerId = null,
        )
        s = when (s.afterLastSpeech) {
            AfterLastSpeech.GAME_OVER -> enterGameOver(s, s.winner)
            AfterLastSpeech.START_DAY -> beginDay(cleared)
            AfterLastSpeech.BEGIN_NIGHT -> beginNight(cleared)
            null -> beginNight(cleared)
        }
    }

    fun lastSpeechBack() {
        if (s.phase != Phase.LAST_SPEECH) return
        if (s.lastSpeechIndex > 0) {
            val prevIdx = s.lastSpeechIndex - 1
            s = s.copy(
                lastSpeechIndex = prevIdx,
                speakerId = s.lastSpeechQueue[prevIdx],
            )
            return
        }
        when (s.lastSpeechSourcePhase) {
            Phase.MORNING -> {
                s = s.copy(
                    phase = Phase.MORNING,
                    lastSpeechQueue = emptyList(),
                    lastSpeechIndex = 0,
                    afterLastSpeech = null,
                    lastSpeechSourcePhase = null,
                    speakerId = null,
                )
            }
            Phase.VOTE -> {
                val votedIds = s.lastVotedOutIds
                val restoredPlayers = s.players.map {
                    if (it.id in votedIds && it.deathReasonKey == "death_vote" && it.deathDay == s.dayNumber) {
                        it.copy(alive = true, deathReasonKey = null, deathDay = 0)
                    } else it
                }
                s = s.copy(
                    players = restoredPlayers,
                    phase = if (s.previousTieSet.isNotEmpty() && votedIds.size > 1) Phase.RAISE_VOTE else Phase.VOTE,
                    lastSpeechQueue = emptyList(),
                    lastSpeechIndex = 0,
                    afterLastSpeech = null,
                    lastSpeechSourcePhase = null,
                    lastVotedOutIds = emptyList(),
                    removedBeforeNight2 = if (s.dayNumber == 1) {
                        (s.removedBeforeNight2 - votedIds.size).coerceAtLeast(0)
                    } else s.removedBeforeNight2,
                    voteOutcomeDecidedToday = false,
                    speakerId = null,
                    winner = null,
                )
            }
            else -> Unit
        }
    }

    fun gameOverBack() {
        if (s.phase != Phase.GAME_OVER) return
        if (s.lastSpeechQueue.isNotEmpty()) {
            val idx = s.lastSpeechQueue.lastIndex
            s = s.copy(
                phase = Phase.LAST_SPEECH,
                lastSpeechIndex = idx,
                speakerId = s.lastSpeechQueue[idx],
            )
        }
    }

    // ------------------------------------------------------------- фоли, вилучення, ППК (§6)
    fun addFoul(playerId: Int) {
        val p = s.player(playerId)
        if (!p.alive) return
        val fouls = p.fouls + 1
        if (fouls >= FiimRules.FOULS_REMOVE) {
            removePlayerImmediate(playerId, "death_fouls", fouls)
            return
        }
        val speechSkip = fouls == FiimRules.FOULS_SKIP_SPEECH
        val updated = p.copy(
            fouls = fouls,
            speechSkipPending = if (speechSkip) true else p.speechSkipPending,
        )
        val logEntry = if (speechSkip) {
            LogEntry("log_skip_speech_set", listOf(p.name, fouls))
        } else {
            LogEntry("log_foul_warn", listOf(p.name, fouls))
        }
        s = s.copy(
            players = s.players.map { if (it.id == playerId) updated else it },
            log = s.log + logEntry,
        )
    }

    /** Негайна дискваліфікація гравця без останнього слова (§6.5, §6.7). */
    fun disqualifyPlayer(playerId: Int) {
        val p = s.player(playerId)
        if (!p.alive) return
        removePlayerImmediate(playerId, "death_dq", p.fouls)
    }

    private fun removePlayerImmediate(playerId: Int, reasonKey: String, newFouls: Int) {
        val p = s.player(playerId)
        val origPhase = s.phase
        val isBeforeNight2 = s.nightNumber < 2
        val cancelVote = origPhase != Phase.SETUP && origPhase != Phase.DEAL && origPhase != Phase.GAME_OVER

        var st = s.copy(
            players = s.players.map {
                if (it.id == playerId) {
                    it.copy(
                        fouls = newFouls,
                        alive = false,
                        speechSkipPending = false,
                        deathReasonKey = reasonKey,
                        deathDay = s.dayNumber,
                    )
                } else it
            },
            nominations = s.nominations.filterNot { it.targetId == playerId },
            voteCandidates = s.voteCandidates.filterNot { it == playerId },
            votes = s.votes - playerId,
            idleNightCount = 0,
            removedBeforeNight2 = if (isBeforeNight2) s.removedBeforeNight2 + 1 else s.removedBeforeNight2,
            skipVotesRemaining = if (cancelVote) s.skipVotesRemaining + 1 else s.skipVotesRemaining,
            log = s.log + LogEntry(
                if (reasonKey == "death_fouls") "log_foul_out" else "log_dq_out",
                listOf(p.name),
            ),
        )

        val (isOver, winner) = checkWinState(st)
        if (isOver) {
            s = enterGameOver(st, winner)
            return
        }

        // §7.1: вилучення під час голосування/перестрілки/підйому скасовує поточне голосування.
        if ((origPhase == Phase.VOTE || origPhase == Phase.REVOTE_SPEECH || origPhase == Phase.RAISE_VOTE) &&
            !st.voteOutcomeDecidedToday
        ) {
            s = beginNight(
                st.copy(
                    skipVotesRemaining = (st.skipVotesRemaining - 1).coerceAtLeast(0),
                    voteOutcomeDecidedToday = true,
                    log = st.log + LogEntry("log_vote_skipped_removal"),
                ),
            )
            return
        }

        // Якщо вилучили поточного мовця дня — переходимо далі.
        if (origPhase == Phase.DAY && st.speakerId == playerId) {
            val next = advanceToNextSpeaker(st.copy(spokenIds = st.spokenIds + playerId))
            st = if (next.speakerId == null) finishDaySpeeches(next) else next
        }

        s = st
    }

    fun removeFoul(playerId: Int) {
        val p = s.player(playerId)
        if (p.fouls == 0) return
        if (!p.alive && p.deathReasonKey != "death_fouls") return
        val fouls = p.fouls - 1
        val revived = !p.alive && p.deathReasonKey == "death_fouls" && fouls < FiimRules.FOULS_REMOVE
        val updated = p.copy(
            fouls = fouls,
            speechSkipPending = if (fouls < FiimRules.FOULS_SKIP_SPEECH) false else p.speechSkipPending,
            alive = if (revived) true else p.alive,
            deathReasonKey = if (revived) null else p.deathReasonKey,
            deathDay = if (revived) 0 else p.deathDay,
        )
        var st = s.copy(
            players = s.players.map { if (it.id == playerId) updated else it },
            log = s.log + LogEntry("log_foul_removed", listOf(p.name, fouls)),
        )
        if (revived) {
            st = st.copy(
                skipVotesRemaining = (st.skipVotesRemaining - 1).coerceAtLeast(0),
                removedBeforeNight2 = if (st.nightNumber < 2) (st.removedBeforeNight2 - 1).coerceAtLeast(0) else st.removedBeforeNight2,
                winner = null,
                isDraw = false,
            )
        }
        s = st
    }

    /** §6.8: Поразка протилежній команді (ППК). */
    fun awardOppositeTeamVictory(offendingFaction: Faction) {
        val winner = if (offendingFaction == Faction.RED) Faction.BLACK else Faction.RED
        s = s.copy(
            phase = Phase.GAME_OVER,
            winner = winner,
            isDraw = false,
            ppkReason = true,
            lastSpeechQueue = emptyList(),
            log = s.log + LogEntry("log_ppk", listOf(winnerKey(winner))),
        )
    }

    // ------------------------------------------------------------- перемога (§1.4)
    private fun checkWinState(state: GameState): Pair<Boolean, Faction?> {
        val alive = state.players.filter { it.alive }
        val black = alive.count { it.role.isBlack }
        val red = alive.size - black
        val winner = when {
            red > 0 && black == 0 -> Faction.RED
            black > 0 && black >= red -> Faction.BLACK
            else -> null
        }
        return (winner != null || alive.isEmpty()) to winner
    }

    private fun enterGameOver(state: GameState, winner: Faction?): GameState {
        val log = if (winner != null && state.log.lastOrNull()?.key != winnerKey(winner)) {
            state.log + LogEntry(winnerKey(winner))
        } else state.log
        return state.copy(
            phase = Phase.GAME_OVER,
            winner = winner,
            isDraw = winner == null && state.isDraw,
            log = log,
        )
    }

    fun backToSetup() {
        s = GameState(setup = s.setup)
    }

    fun newGameSameTable() {
        s = GameState(setup = s.setup)
    }

    fun reset() {
        s = GameState()
    }
}
