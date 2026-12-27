package com.serg.mafia.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.serg.mafia.data.MafiaStore
import java.util.UUID

/**
 * Повна логіка ведучого за офіційними правилами ФІІМ (редакція від 1 лютого 2026 р.).
 * 10 гравців (6 мирних, 1 шериф, 2 мафії, 1 дон).
 */
class GameViewModel(
    private val savedStateHandle: SavedStateHandle? = null,
    private var store: MafiaStore? = null,
) : ViewModel() {

    private val _s = mutableStateOf(savedStateHandle?.get<GameState>(KEY_STATE) ?: GameState())
    var s: GameState
        get() = _s.value
        private set(value) {
            _s.value = value
            savedStateHandle?.set(KEY_STATE, value)
        }

    var roster by mutableStateOf<List<String>>(store?.loadRoster() ?: emptyList())
        private set

    var history by mutableStateOf<List<GameRecord>>(store?.loadHistory() ?: emptyList())
        private set

    val standings: List<PlayerStanding>
        get() = computeStandings(history)

    val overallStats: List<OverallPlayerStat>
        get() = computeOverallStats(history)

    val currentGameRecord: GameRecord?
        get() = if (s.currentGameId.isNotEmpty()) {
            history.firstOrNull { it.id == s.currentGameId }
        } else null

    init {
        savedStateHandle?.set(KEY_STATE, s)
    }

    companion object {
        const val KEY_STATE = "mafia_fiim_game_state"
    }

    fun attachStore(newStore: MafiaStore) {
        if (store != null) return
        store = newStore
        roster = newStore.loadRoster()
        history = newStore.loadHistory()
        val loadedTimers = newStore.loadTimers()
        s = s.copy(setup = s.setup.copy(timers = loadedTimers))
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
        Regex("^(Гравець|Игрок|Player)\\s+\\d+$").matches(name.trim())

    // ------------------------------------------------------------- таймери
    fun updateTimers(config: TimerConfig) {
        s = s.copy(setup = s.setup.copy(timers = config))
        store?.saveTimers(config)
    }

    fun resetTimers() {
        val current = s.setup.timers
        updateTimers(
            TimerConfig(
                daySoundEnabled = current.daySoundEnabled,
                nightSoundEnabled = current.nightSoundEnabled,
            ),
        )
    }

    // ------------------------------------------------------------- експорт / імпорт історії
    fun exportBackupJson(): String =
        com.serg.mafia.data.PrefsMafiaStore.encodeBackup(roster, history)

    /** Повертає Pair(додано партій, додано гравців у список). */
    fun importBackupJson(raw: String): Result<Pair<Int, Int>> = runCatching {
        val backup = com.serg.mafia.data.PrefsMafiaStore.decodeBackup(raw)
        val existingIds = history.map { it.id }.toSet()
        val newGames = backup.history.filter { it.id !in existingIds }
        val mergedHistory = (history + newGames).sortedByDescending { it.timestampMs }
        history = mergedHistory
        store?.saveHistory(mergedHistory)

        val existingLower = roster.map { normalizePlayerName(it).lowercase() }.toMutableSet()
        val newNames = buildList {
            (backup.roster + newGames.flatMap { g -> g.players.map { it.name } }).forEach { rawName ->
                val name = normalizePlayerName(rawName)
                if (name.isNotEmpty() && !isDefaultName(name) && existingLower.add(name.lowercase())) {
                    add(name)
                }
            }
        }
        if (newNames.isNotEmpty()) {
            val mergedRoster = (roster + newNames).sortedWith(String.CASE_INSENSITIVE_ORDER)
            roster = mergedRoster
            store?.saveRoster(mergedRoster)
        }
        newGames.size to newNames.size
    }

    // ------------------------------------------------------------- список гравців та налаштування
    fun addPlayerToRoster(rawName: String) {
        val name = normalizePlayerName(rawName)
        if (name.isEmpty() || isDefaultName(name)) return
        if (roster.any { normalizePlayerName(it).equals(name, ignoreCase = true) }) return
        val updated = (roster + name).sortedWith(String.CASE_INSENSITIVE_ORDER)
        roster = updated
        store?.saveRoster(updated)
    }

    fun removePlayerFromRoster(name: String) {
        val updated = roster.filterNot { it == name }
        roster = updated
        store?.saveRoster(updated)
    }

    fun renameRosterPlayer(oldName: String, rawNewName: String) {
        val oldNorm = normalizePlayerName(oldName)
        val newName = normalizePlayerName(rawNewName)
        if (oldNorm.isEmpty() || newName.isEmpty() || newName == oldName) return
        if (roster.any { it != oldName && normalizePlayerName(it).equals(newName, ignoreCase = true) }) return

        val updatedRoster = roster.map { if (it == oldName) newName else it }
            .sortedWith(String.CASE_INSENSITIVE_ORDER)
        roster = updatedRoster
        store?.saveRoster(updatedRoster)

        // Оновити ім'я також у поточній розсадці, якщо там стоїть цей гравець
        val updatedNames = s.setup.names.map {
            if (normalizePlayerName(it).equals(oldNorm, ignoreCase = true)) newName else it
        }
        s = s.copy(setup = s.setup.copy(names = updatedNames))

        // Оновити ім'я у всіх попередніх партіях, щоб історія та бали не розділялися
        val updatedHistory = history.map { record ->
            val playersChanged = record.players.any {
                normalizePlayerName(it.name).equals(oldNorm, ignoreCase = true)
            }
            val bmChanged = record.bestMovePlayerName?.let {
                normalizePlayerName(it).equals(oldNorm, ignoreCase = true)
            } == true
            val logChanged = record.log.any { entry ->
                entry.args.any { arg ->
                    arg is String && normalizePlayerName(arg).equals(oldNorm, ignoreCase = true)
                }
            }
            if (!playersChanged && !bmChanged && !logChanged) {
                record
            } else {
                record.copy(
                    players = record.players.map { p ->
                        if (normalizePlayerName(p.name).equals(oldNorm, ignoreCase = true)) {
                            p.copy(name = newName)
                        } else p
                    },
                    bestMovePlayerName = if (bmChanged) newName else record.bestMovePlayerName,
                    log = record.log.map { entry ->
                        entry.copy(
                            args = entry.args.map { arg ->
                                if (arg is String && normalizePlayerName(arg).equals(oldNorm, ignoreCase = true)) {
                                    newName
                                } else arg
                            },
                        )
                    },
                )
            }
        }
        if (updatedHistory != history) {
            history = updatedHistory
            store?.saveHistory(updatedHistory)
        }
    }

    /** Призначити гравця на місце; нове ім'я автоматично додається до списку гравців. */
    fun selectPlayerForSeat(index: Int, rawName: String) {
        val name = normalizePlayerName(rawName)
        val finalName = name.ifEmpty { defaultName(index + 1) }
        val names = s.setup.names.toMutableList()
        if (index in names.indices) {
            names[index] = finalName
            s = s.copy(setup = s.setup.copy(names = names))
        }
        if (name.isNotEmpty() && !isDefaultName(name)) {
            addPlayerToRoster(name)
        }
    }

    fun renamePlayer(index: Int, name: String) {
        val names = s.setup.names.toMutableList()
        if (index in names.indices) names[index] = name
        s = s.copy(setup = s.setup.copy(names = names))
    }

    fun shuffleSeats() {
        val currentNames = s.setup.seatNames
        s = s.copy(setup = s.setup.copy(names = currentNames.shuffled()))
    }

    fun updateSetup(transform: (Setup) -> Setup) {
        val updated = transform(s.setup).normalized()
        s = s.copy(setup = updated)
    }

    // ------------------------------------------------------------- історія партій і протокол
    private fun buildGameRecord(state: GameState): GameRecord {
        val existing = history.firstOrNull { it.id == state.currentGameId }
        val existingPlayersBySeat = existing?.players?.associateBy { it.seat }.orEmpty()
        val bmPlayer = state.playerOrNull(state.bestMovePlayerId)

        val playerRecords = state.players.map { p ->
            val seat = p.id + 1
            val prev = existingPlayersBySeat[seat]
            val killedNight2 = !state.setup.nonClassic && p.deathReasonKey == "death_night" && p.deathDay == 2
            val removed = p.deathReasonKey == "death_fouls" || p.deathReasonKey == "death_dq"
            GamePlayerRecord(
                seat = seat,
                name = p.name,
                role = p.role,
                aliveAtEnd = p.alive,
                fouls = p.fouls,
                deathReasonKey = p.deathReasonKey,
                deathDay = p.deathDay,
                removedByFoulOrDq = removed,
                killedFirstShootingNight = killedNight2,
                ppkOffender = prev?.ppkOffender ?: false,
                judgeBonus = prev?.judgeBonus ?: 0.0,
                smallPenalties = prev?.smallPenalties ?: 0,
                largePenalties = prev?.largePenalties ?: 0,
                disciplinaryPenalty = prev?.disciplinaryPenalty ?: 0.0,
            )
        }

        return GameRecord(
            id = state.currentGameId.ifEmpty { UUID.randomUUID().toString() },
            timestampMs = if (state.currentGameStartedMs > 0L) state.currentGameStartedMs else System.currentTimeMillis(),
            winner = state.winner,
            isDraw = state.isDraw,
            ppkReason = state.ppkReason,
            isNonClassic = state.setup.nonClassic,
            bestMovePlayerName = if (state.setup.nonClassic) null else bmPlayer?.name,
            bestMovePlayerRole = if (state.setup.nonClassic) null else bmPlayer?.role,
            bestMoveSeats = if (state.setup.nonClassic) emptyList() else state.bestMovePicks.sorted().map { it + 1 },
            bestMoveBlackHits = if (state.setup.nonClassic) 0 else state.bestMoveBlackHits,
            players = playerRecords,
            log = state.log,
        )
    }

    private fun saveCurrentGameRecord(state: GameState) {
        if (state.players.isEmpty()) return
        val record = buildGameRecord(state)
        val idx = history.indexOfFirst { it.id == record.id }
        val updated = if (idx >= 0) {
            history.toMutableList().apply { set(idx, record) }
        } else {
            listOf(record) + history
        }
        history = updated
        store?.saveHistory(updated)
    }

    fun updateGameRecord(updated: GameRecord) {
        val idx = history.indexOfFirst { it.id == updated.id }
        val newList = if (idx >= 0) {
            history.toMutableList().apply { set(idx, updated) }
        } else {
            listOf(updated) + history
        }
        history = newList
        store?.saveHistory(newList)
    }

    fun deleteGameRecord(id: String) {
        val updated = history.filterNot { it.id == id }
        history = updated
        store?.saveHistory(updated)
    }

    fun clearHistory() {
        history = emptyList()
        store?.saveHistory(emptyList())
    }

    // ------------------------------------------------------------- роздача
    fun startDeal() {
        val effectiveSetup = s.setup.normalized()
        val names = effectiveSetup.seatNames
        // Автоматично додаємо всі нетипові імена зі столу до списку гравців
        names.forEach { addPlayerToRoster(it) }

        val roles = effectiveSetup.deal()
        val players = List(effectiveSetup.playerCount) { i ->
            val name = normalizePlayerName(names[i]).ifBlank { defaultName(i + 1) }
            Player(id = i, name = name, role = roles[i])
        }
        val initialLog = buildList {
            add(
                LogEntry(
                    if (effectiveSetup.nonClassic) "log_game_started_nonclassic" else "log_game_started",
                    listOf(players.size),
                ),
            )
            add(LogEntry("log_roles_header"))
            players.forEach { p ->
                add(LogEntry("log_deal_role", listOf(p.id + 1, p.name, p.role.titleKey)))
            }
        }
        s = GameState(
            setup = effectiveSetup,
            players = players,
            phase = Phase.DEAL,
            currentGameId = UUID.randomUUID().toString(),
            currentGameStartedMs = System.currentTimeMillis(),
            dealIndex = 0,
            nightNumber = 1,
            log = initialLog,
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
                log = s.log + LogEntry("log_night", listOf(1)) + LogEntry("log_first_night_intro"),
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
    /** Обчислює першого живого мовця (§4.3.2 або випадковий режим для некласики). */
    private fun findDayFirstSpeaker(
        setup: Setup,
        players: List<Player>,
        nextDay: Int,
        prevFirstId: Int?,
    ): Int? {
        val alive = players.filter { it.alive }
        if (alive.isEmpty()) return null
        val order = if (setup.nonClassic) setup.dayStartOrder else DayStartOrder.CLASSIC_SHIFT
        return when (order) {
            DayStartOrder.RANDOM_EVERY_DAY -> alive.random().id
            DayStartOrder.RANDOM_FIRST_THEN_SHIFT -> {
                if (nextDay <= 1 || prevFirstId == null) {
                    alive.random().id
                } else {
                    val prevIdx = players.indexOfFirst { it.id == prevFirstId }
                    val start = if (prevIdx >= 0) (prevIdx + 1) % players.size else 0
                    val ordered = players.drop(start) + players.take(start)
                    ordered.firstOrNull { it.alive }?.id
                }
            }
            DayStartOrder.CLASSIC_SHIFT -> {
                val start = if (nextDay <= 1 || prevFirstId == null) {
                    0
                } else {
                    val prevIdx = players.indexOfFirst { it.id == prevFirstId }
                    if (prevIdx >= 0) (prevIdx + 1) % players.size else 0
                }
                val ordered = players.drop(start) + players.take(start)
                ordered.firstOrNull { it.alive }?.id
            }
        }
    }

    private fun beginDay(base: GameState = s): GameState {
        val nextDay = base.dayNumber + 1
        val firstSpeakerId = findDayFirstSpeaker(base.setup, base.players, nextDay, base.lastDayFirstSpeakerId)
        val fresh = base.copy(
            phase = Phase.DAY,
            dayNumber = nextDay,
            spokenIds = emptyList(),
            speakerId = null,
            prevDayFirstSpeakerId = base.lastDayFirstSpeakerId,
            lastDayFirstSpeakerId = firstSpeakerId,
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
        s = if (st.dayNumber == 1) {
            st.copy(
                phase = Phase.FIRST_NIGHT,
                dayNumber = 0,
                firstNightStepIndex = st.firstNightSteps.lastIndex,
                lastDayFirstSpeakerId = null,
                prevDayFirstSpeakerId = null,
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
                lastDayFirstSpeakerId = st.prevDayFirstSpeakerId,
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
    /** Сума голосів не може перевищувати кількість живих гравців (§4.4.7). */
    fun setVote(candidateId: Int, count: Int) {
        if (candidateId !in s.voteCandidates) return
        val othersSum = s.votes.filterKeys { it != candidateId }.values.sum()
        val maxForCandidate = (s.alivePlayers.size - othersSum).coerceAtLeast(0)
        s = s.copy(votes = s.votes + (candidateId to count.coerceIn(0, maxForCandidate)))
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

    val totalCastVotes: Int
        get() = s.votes.values.sum()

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

        val tally = s.voteCandidates.joinToString { id ->
            val p = s.player(id)
            "№${p.id + 1} ${p.name}: ${s.votes[id] ?: 0}"
        }
        val logKey = if (s.previousTieSet.isNotEmpty()) "log_revote_tally" else "log_vote_tally"
        val withTally = s.copy(log = s.log + LogEntry(logKey, listOf(tally)))

        if (leaders.size == 1) {
            s = withTally
            eliminateByVote(leaders)
            return
        }

        if (leaders == withTally.previousTieSet) {
            if (isRaiseForbidden(withTally.alivePlayers.size, leaders.size)) {
                s = beginNight(
                    withTally.copy(
                        voteOutcomeDecidedToday = true,
                        log = withTally.log + LogEntry("log_raise_forbidden"),
                    ),
                )
            } else {
                s = withTally.copy(
                    phase = Phase.RAISE_VOTE,
                    voteCandidates = leaders,
                    raiseVotesFor = 0,
                )
            }
        } else {
            s = withTally.copy(
                phase = Phase.REVOTE_SPEECH,
                voteCandidates = leaders,
                previousTieSet = leaders,
                revoteSpeechIndex = 0,
                speakerId = leaders.first(),
                log = withTally.log + LogEntry(
                    "log_revote",
                    listOf(leaders.joinToString { withTally.player(it).name }),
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
        val alive = s.alivePlayers.size
        val majority = s.raiseVotesFor > alive / 2
        val withLog = s.copy(
            log = s.log + LogEntry("log_raise_tally", listOf(s.raiseVotesFor, alive)),
        )
        if (majority) {
            s = withLog
            eliminateByVote(withLog.voteCandidates)
        } else {
            s = beginNight(
                withLog.copy(
                    voteOutcomeDecidedToday = true,
                    log = withLog.log + LogEntry("log_raise_failed"),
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
        val base = s.copy(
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
        val st = promoteMafiaButterflyIfNeeded(base)
        val (isOver, winner) = checkWinState(st)
        // Завжди 1 хвилина останнього слова (роль НЕ розкривається), навіть якщо гра завершилась!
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

    // ------------------------------------------------------------- ніч 2+ (§4.5 + некласичні ролі)
    private fun beginNight(base: GameState = s): GameState {
        val nextNight = base.nightNumber + 1
        return base.copy(
            phase = Phase.NIGHT,
            nightNumber = nextNight,
            nightStepIndex = 0,
            night = NightActions(),
            lastNight = NightOutcome(),
            nightStartAliveCount = base.alivePlayers.size,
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
                NightStepRole.BUTTERFLY_RED -> n.copy(
                    butterflyRedTarget = targetId,
                    butterflyRedSkipped = if (targetId != null) false else n.butterflyRedSkipped,
                    butterflyRedAir = if (targetId != null) false else n.butterflyRedAir,
                )
                NightStepRole.BUTTERFLY_BLACK -> n.copy(
                    butterflyBlackTarget = targetId,
                    butterflyBlackSkipped = if (targetId != null) false else n.butterflyBlackSkipped,
                    butterflyBlackAir = if (targetId != null) false else n.butterflyBlackAir,
                )
                NightStepRole.BUTTERFLY_MAFIA -> n.copy(
                    butterflyMafiaTarget = targetId,
                    butterflyMafiaSkipped = if (targetId != null) false else n.butterflyMafiaSkipped,
                    butterflyMafiaAir = if (targetId != null) false else n.butterflyMafiaAir,
                )
                NightStepRole.MAFIA_SHOOT -> n.copy(
                    mafiaTarget = targetId,
                    mafiaMissed = if (targetId != null) false else n.mafiaMissed,
                    mafiaAir = if (targetId != null) false else n.mafiaAir,
                )
                NightStepRole.DON_CHECK -> n.copy(
                    donCheck = targetId,
                    donSkipped = if (targetId != null) false else n.donSkipped,
                    donAir = if (targetId != null) false else n.donAir,
                )
                NightStepRole.SHERIFF_CHECK -> n.copy(
                    sheriffCheck = targetId,
                    sheriffSkipped = if (targetId != null) false else n.sheriffSkipped,
                    sheriffAir = if (targetId != null) false else n.sheriffAir,
                )
                NightStepRole.DOCTOR_HEAL -> n.copy(
                    doctorTarget = targetId,
                    doctorSkipped = if (targetId != null) false else n.doctorSkipped,
                    doctorAir = if (targetId != null) false else n.doctorAir,
                )
                NightStepRole.AVENGER_KILL -> n.copy(
                    avengerTarget = targetId,
                    avengerSkipped = if (targetId != null) false else n.avengerSkipped,
                    avengerAir = if (targetId != null) false else n.avengerAir,
                )
                NightStepRole.FREE_SEATING -> n
            },
        )
    }

    fun setNightSpecial(step: NightStepRole, skipped: Boolean = false, air: Boolean = false) {
        val clearTarget = skipped || air
        val n = s.night
        s = s.copy(
            night = when (step) {
                NightStepRole.BUTTERFLY_RED -> n.copy(
                    butterflyRedSkipped = skipped,
                    butterflyRedAir = air,
                    butterflyRedTarget = if (clearTarget) null else n.butterflyRedTarget,
                )
                NightStepRole.BUTTERFLY_BLACK -> n.copy(
                    butterflyBlackSkipped = skipped,
                    butterflyBlackAir = air,
                    butterflyBlackTarget = if (clearTarget) null else n.butterflyBlackTarget,
                )
                NightStepRole.BUTTERFLY_MAFIA -> n.copy(
                    butterflyMafiaSkipped = skipped,
                    butterflyMafiaAir = air,
                    butterflyMafiaTarget = if (clearTarget) null else n.butterflyMafiaTarget,
                )
                NightStepRole.MAFIA_SHOOT -> n.copy(
                    mafiaMissed = skipped,
                    mafiaAir = air,
                    mafiaTarget = if (clearTarget) null else n.mafiaTarget,
                )
                NightStepRole.DON_CHECK -> n.copy(
                    donSkipped = skipped,
                    donAir = air,
                    donCheck = if (clearTarget) null else n.donCheck,
                )
                NightStepRole.SHERIFF_CHECK -> n.copy(
                    sheriffSkipped = skipped,
                    sheriffAir = air,
                    sheriffCheck = if (clearTarget) null else n.sheriffCheck,
                )
                NightStepRole.DOCTOR_HEAL -> n.copy(
                    doctorSkipped = skipped,
                    doctorAir = air,
                    doctorTarget = if (clearTarget) null else n.doctorTarget,
                )
                NightStepRole.AVENGER_KILL -> n.copy(
                    avengerSkipped = skipped,
                    avengerAir = air,
                    avengerTarget = if (clearTarget) null else n.avengerTarget,
                )
                NightStepRole.FREE_SEATING -> n
            },
        )
    }

    fun setMafiaMiss(miss: Boolean) = setNightSpecial(NightStepRole.MAFIA_SHOOT, skipped = miss, air = false)
    fun setMafiaAir(air: Boolean) = setNightSpecial(NightStepRole.MAFIA_SHOOT, skipped = false, air = air)
    fun setDonSpecial(skipped: Boolean = false, air: Boolean = false) = setNightSpecial(NightStepRole.DON_CHECK, skipped, air)
    fun setSheriffSpecial(skipped: Boolean = false, air: Boolean = false) = setNightSpecial(NightStepRole.SHERIFF_CHECK, skipped, air)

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
        val votedIds = s.lastVotedOutIds
        val restoredPlayers = if (votedIds.isNotEmpty()) {
            val revived = s.players.map {
                if (it.id in votedIds && it.deathReasonKey == "death_vote" && it.deathDay == s.dayNumber) {
                    it.copy(alive = true, deathReasonKey = null, deathDay = 0)
                } else it
            }
            val originalMafiaAlive = revived.any { it.alive && (it.role == Role.MAFIA || it.role == Role.DON) }
            if (originalMafiaAlive) revived.map { if (it.promotedToMafia) it.copy(promotedToMafia = false) else it } else revived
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
        val (blockedButterflies, effectiveBlocked) = s.computeButterflyBlocks()

        val mafiaAllBlocked = s.aliveBlack.isNotEmpty() && s.aliveBlack.all { it.id in effectiveBlocked }
        val mafiaKillId = if (!mafiaAllBlocked && !n.mafiaMissed && !n.mafiaAir && s.aliveBlack.isNotEmpty()) {
            n.mafiaTarget
        } else null

        val avengerAlive = s.aliveHolders(Role.AVENGER).firstOrNull()
        val avengerBlocked = avengerAlive != null && avengerAlive.id in effectiveBlocked
        val avengerKillId = if (avengerAlive != null && !avengerBlocked && !n.avengerSkipped && !n.avengerAir) {
            n.avengerTarget
        } else null

        val doctorAlive = s.aliveHolders(Role.DOCTOR).firstOrNull()
        val doctorBlocked = doctorAlive != null && doctorAlive.id in effectiveBlocked
        val healedId = if (doctorAlive != null && !doctorBlocked && !n.doctorSkipped && !n.doctorAir) {
            n.doctorTarget
        } else null

        val rawKills = listOfNotNull(mafiaKillId, avengerKillId).distinct()
        val killedIds = rawKills.filter { it != healedId }
        val savedId = rawKills.firstOrNull { it == healedId }

        val sheriffAlive = s.aliveHolders(Role.SHERIFF).firstOrNull()
        val sheriffBlocked = sheriffAlive != null && sheriffAlive.id in effectiveBlocked
        val sheriffResult = if (sheriffAlive != null && !sheriffBlocked && !n.sheriffSkipped && !n.sheriffAir && n.sheriffCheck != null) {
            val target = s.player(n.sheriffCheck)
            target.id to target.role.checksAs
        } else null

        val donAlive = s.aliveHolders(Role.DON).firstOrNull()
        val donBlocked = donAlive != null && donAlive.id in effectiveBlocked
        val donCheckTarget = if (donAlive != null && !donBlocked && !n.donSkipped && !n.donAir) {
            s.playerOrNull(n.donCheck)
        } else null
        val donFound = donCheckTarget != null && donCheckTarget.role == Role.SHERIFF

        val playersAfterKills = if (killedIds.isNotEmpty()) {
            s.players.map {
                if (it.id in killedIds) {
                    it.copy(alive = false, deathReasonKey = "death_night", deathDay = s.nightNumber)
                } else it
            }
        } else s.players

        val newIdleCount = if (killedIds.isEmpty() && playersAfterKills.count { it.alive } == s.nightStartAliveCount) {
            s.idleNightCount + 1
        } else {
            0
        }

        val logLines = buildList {
            // Лог дій метеликів (некласичний режим)
            blockedButterflies.sorted().forEach { bid ->
                val bp = s.player(bid)
                add(LogEntry("log_butterfly_mutual_block", listOf(bp.role.titleKey, bp.id + 1, bp.name)))
            }
            s.players.filter { it.alive && it.isActingButterfly && it.id !in blockedButterflies }.forEach { bp ->
                val act = when (bp.role) {
                    Role.BUTTERFLY_RED -> n.actionFor(NightStepRole.BUTTERFLY_RED)
                    Role.BUTTERFLY_BLACK -> n.actionFor(NightStepRole.BUTTERFLY_BLACK)
                    Role.BUTTERFLY_MAFIA -> n.actionFor(NightStepRole.BUTTERFLY_MAFIA)
                    else -> SingleNightAction()
                }
                when {
                    act.skipped -> add(LogEntry("log_role_skipped", listOf(bp.role.titleKey)))
                    act.air -> add(LogEntry("log_role_air", listOf(bp.role.titleKey)))
                    act.targetId != null -> {
                        val tp = s.player(act.targetId)
                        add(LogEntry("log_butterfly_block", listOf(bp.role.titleKey, tp.id + 1, tp.name)))
                    }
                }
            }
            // Мафія
            when {
                mafiaAllBlocked -> add(LogEntry("log_role_blocked", listOf(Role.MAFIA.titleKey)))
                n.mafiaAir -> add(LogEntry("log_mafia_air", listOf(s.nightNumber)))
                mafiaKillId == null -> add(LogEntry("log_no_victims", listOf(s.nightNumber)))
                mafiaKillId == healedId -> add(LogEntry("log_doctor_saved", listOf(mafiaKillId + 1, s.player(mafiaKillId).name)))
                else -> add(LogEntry("log_killed", listOf(s.nightNumber, s.player(mafiaKillId).name)))
            }
            // Месник (маніяк)
            if (avengerAlive != null) {
                when {
                    avengerBlocked -> add(LogEntry("log_role_blocked", listOf(Role.AVENGER.titleKey)))
                    n.avengerSkipped -> add(LogEntry("log_role_skipped", listOf(Role.AVENGER.titleKey)))
                    n.avengerAir -> add(LogEntry("log_role_air", listOf(Role.AVENGER.titleKey)))
                    avengerKillId != null && avengerKillId == healedId -> {
                        if (savedId != mafiaKillId) {
                            add(LogEntry("log_doctor_saved", listOf(avengerKillId + 1, s.player(avengerKillId).name)))
                        }
                    }
                    avengerKillId != null -> add(LogEntry("log_avenger_killed", listOf(avengerKillId + 1, s.player(avengerKillId).name)))
                }
            }
            // Лікар
            if (doctorAlive != null) {
                when {
                    doctorBlocked -> add(LogEntry("log_role_blocked", listOf(Role.DOCTOR.titleKey)))
                    n.doctorSkipped -> add(LogEntry("log_role_skipped", listOf(Role.DOCTOR.titleKey)))
                    n.doctorAir -> add(LogEntry("log_role_air", listOf(Role.DOCTOR.titleKey)))
                    healedId != null && savedId == null -> {
                        add(LogEntry("log_doctor_heal", listOf(healedId + 1, s.player(healedId).name)))
                    }
                }
            }
            // Дон
            if (donAlive != null) {
                when {
                    donBlocked -> add(LogEntry("log_role_blocked", listOf(Role.DON.titleKey)))
                    n.donSkipped -> add(LogEntry("log_don_skipped"))
                    n.donAir -> add(LogEntry("log_don_air"))
                    donCheckTarget != null -> add(
                        LogEntry(
                            if (donFound) "log_don_found" else "log_don_miss",
                            listOf(donCheckTarget.id + 1, donCheckTarget.name),
                        ),
                    )
                }
            }
            // Шериф
            if (sheriffAlive != null) {
                when {
                    sheriffBlocked -> add(LogEntry("log_role_blocked", listOf(Role.SHERIFF.titleKey)))
                    n.sheriffSkipped -> add(LogEntry("log_sheriff_skipped"))
                    n.sheriffAir -> add(LogEntry("log_sheriff_air"))
                    sheriffResult != null -> {
                        val target = s.player(sheriffResult.first)
                        add(
                            LogEntry(
                                "log_sheriff_check",
                                listOf(target.id + 1, target.name, if (sheriffResult.second.isRed) "червоний" else "чорний"),
                            ),
                        )
                    }
                }
            }
        }

        val updated = promoteMafiaButterflyIfNeeded(
            s.copy(
                players = playersAfterKills,
                lastNight = NightOutcome(
                    killedIds = killedIds,
                    healedId = healedId,
                    sheriffResult = sheriffResult,
                    donFoundSheriff = donFound,
                    blockedIds = effectiveBlocked,
                ),
                idleNightCount = newIdleCount,
                log = s.log + logLines,
            ),
        )

        // §7.7: 3 ночі поспіль без зміни кількості живих → нічия
        if (killedIds.isEmpty() && newIdleCount >= FiimRules.DRAW_IDLE_NIGHTS) {
            val drawn = updated.copy(
                phase = Phase.GAME_OVER,
                winner = null,
                isDraw = true,
                log = updated.log + LogEntry("win_draw"),
            )
            saveCurrentGameRecord(drawn)
            return drawn
        }

        val (_, winner) = checkWinState(updated)

        // §4.5.9 / §7.10: найкращий хід ТІЛЬКИ в класичному режимі, 2-га ніч, < 2 вибулих
        val eligibleBestMove = !s.setup.nonClassic &&
            killedIds.size == 1 &&
            s.nightNumber == 2 &&
            s.removedBeforeNight2 < 2

        return if (eligibleBestMove) {
            updated.copy(
                phase = Phase.BEST_MOVE,
                bestMovePlayerId = killedIds.first(),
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

    private val Faction.isRed: Boolean get() = this == Faction.RED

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
        val killedIds = s.lastNight.killedIds
        val (isOver, winner) = checkWinState(s)
        if (killedIds.isNotEmpty()) {
            s = s.copy(
                phase = Phase.LAST_SPEECH,
                lastSpeechQueue = killedIds,
                lastSpeechIndex = 0,
                speakerId = killedIds.first(),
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
        val killedIds = s.lastNight.killedIds
        val restoredPlayers = if (killedIds.isNotEmpty()) {
            val revived = s.players.map {
                if (it.id in killedIds && it.deathReasonKey == "death_night" && it.deathDay == s.nightNumber) {
                    it.copy(alive = true, deathReasonKey = null, deathDay = 0)
                } else it
            }
            val originalMafiaAlive = revived.any { it.alive && (it.role == Role.MAFIA || it.role == Role.DON) }
            if (originalMafiaAlive) revived.map { if (it.promotedToMafia) it.copy(promotedToMafia = false) else it } else revived
        } else s.players
        val isNight2 = s.nightNumber == 2
        s = s.copy(
            players = restoredPlayers,
            phase = Phase.NIGHT,
            nightStepIndex = s.nightSteps.lastIndex,
            lastNight = NightOutcome(),
            bestMovePlayerId = if (isNight2) null else s.bestMovePlayerId,
            bestMovePicks = if (isNight2) emptyList() else s.bestMovePicks,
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
        val outcomeAlreadyDecided = s.winner != null || s.isDraw
        val isBeforeNight2 = s.nightNumber < 2
        val cancelVote = !outcomeAlreadyDecided &&
            origPhase != Phase.SETUP && origPhase != Phase.DEAL && origPhase != Phase.GAME_OVER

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
            idleNightCount = if (outcomeAlreadyDecided) s.idleNightCount else 0,
            removedBeforeNight2 = if (isBeforeNight2) s.removedBeforeNight2 + 1 else s.removedBeforeNight2,
            skipVotesRemaining = if (cancelVote) s.skipVotesRemaining + 1 else s.skipVotesRemaining,
            log = s.log + LogEntry(
                if (reasonKey == "death_fouls") "log_foul_out" else "log_dq_out",
                listOf(p.name),
            ),
        )

        // §7.9: якщо результат гри вже вирішено (триває останнє слово), результат не змінюється й промову не обриваємо!
        if (outcomeAlreadyDecided) {
            s = st
            if (origPhase == Phase.GAME_OVER) {
                saveCurrentGameRecord(st)
            }
            return
        }

        st = promoteMafiaButterflyIfNeeded(st)
        val (isOver, winner) = checkWinState(st)
        if (isOver) {
            s = enterGameOver(st, winner)
            return
        }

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
        val finished = s.copy(
            phase = Phase.GAME_OVER,
            winner = winner,
            isDraw = false,
            ppkReason = true,
            lastSpeechQueue = emptyList(),
            log = s.log + LogEntry("log_ppk", listOf(if (winner == Faction.RED) "місто" else "мафія")),
        )
        s = finished
        saveCurrentGameRecord(finished)
    }

    // ------------------------------------------------------------- промоушн метелика-мафіозі та перемога
    private fun promoteMafiaButterflyIfNeeded(state: GameState): GameState {
        val hasActingMafia = state.players.any { it.alive && it.isActingMafia }
        if (hasActingMafia) return state
        val candidate = state.players.firstOrNull { it.alive && it.role == Role.BUTTERFLY_MAFIA && !it.promotedToMafia }
            ?: return state
        return state.copy(
            players = state.players.map {
                if (it.id == candidate.id) it.copy(promotedToMafia = true) else it
            },
            log = state.log + LogEntry("log_butterfly_promoted", listOf(candidate.id + 1, candidate.name)),
        )
    }

    private fun checkWinState(state: GameState): Pair<Boolean, Faction?> {
        val alive = state.players.filter { it.alive }
        val black = alive.count { it.countsAsBlackInBalance }
        val red = alive.count { it.countsAsRedInBalance }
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
        val finished = state.copy(
            phase = Phase.GAME_OVER,
            winner = winner,
            isDraw = winner == null && state.isDraw,
            log = log,
        )
        saveCurrentGameRecord(finished)
        return finished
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
