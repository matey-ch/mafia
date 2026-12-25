package com.serg.mafia.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel

/**
 * Вся партия живёт здесь: ViewModel переживает поворот и сворачивание,
 * а телефон в мафии крутится по рукам постоянно.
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
        const val KEY_STATE = "mafia_game_state"
    }

    /** Как называть игрока без имени — шаблон приходит из UI на языке интерфейса. */
    var defaultNamePattern: String = "Player %d"

    private fun defaultName(n: Int): String = String.format(defaultNamePattern, n)

    /** Сменить язык интерфейса: он же язык имён по умолчанию. */
    fun setLang(code: String, namePattern: String) {
        defaultNamePattern = namePattern
        val renamedDefaults = s.setup.names.mapIndexed { i, name ->
            if (isDefaultName(name)) defaultName(i + 1) else name
        }
        s = s.copy(setup = s.setup.copy(lang = code, names = renamedDefaults))
    }

    private fun isDefaultName(name: String): Boolean =
        Regex("^(Гравець|Игрок|Player)\\s+\\d+$").matches(name.trim())

    // ------------------------------------------------------------- настройка
    fun updateSetup(block: (Setup) -> Setup) {
        val old = s.setup
        val new = block(old)
        val names = if (new.playerCount != old.names.size) {
            List(new.playerCount) { i -> new.names.getOrNull(i) ?: defaultName(i + 1) }
        } else {
            new.names
        }
        s = s.copy(setup = new.copy(names = names))
    }

    fun renamePlayer(index: Int, name: String) {
        val names = s.setup.names.toMutableList()
        if (index in names.indices) names[index] = name
        s = s.copy(setup = s.setup.copy(names = names))
    }

    // ------------------------------------------------------------- раздача
    fun startDeal() {
        val roles = s.setup.deal()
        val players = s.setup.names.mapIndexed { i, name ->
            Player(id = i, name = name.ifBlank { "#${i + 1}" }, role = roles[i])
        }
        s = GameState(
            setup = s.setup,
            players = players,
            phase = Phase.DEAL,
            dealIndex = 0,
            log = listOf(LogEntry("log_game_started", listOf(players.size))),
        )
    }

    fun dealNext() {
        val next = s.dealIndex + 1
        s = if (next >= s.players.size) {
            s.copy(phase = Phase.INTRO_NIGHT, introStepIndex = 0, dealIndex = next)
        } else {
            s.copy(dealIndex = next)
        }
    }

    fun dealBack() {
        if (s.dealIndex > 0) {
            s = s.copy(dealIndex = s.dealIndex - 1)
        }
    }

    // ------------------------------------------------------------- знакомство
    fun introNext() {
        val next = s.introStepIndex + 1
        s = if (next >= s.introSteps.size) {
            startSpeechRound(Phase.INTRO_DAY, s.copy(dayNumber = 0))
        } else {
            s.copy(introStepIndex = next)
        }
    }

    fun introBack() {
        if (s.introStepIndex > 0) {
            s = s.copy(introStepIndex = s.introStepIndex - 1)
        }
    }

    // ------------------------------------------------------------- речи
    private fun startSpeechRound(phase: Phase, base: GameState = s): GameState {
        val fresh = base.copy(
            phase = phase,
            spokenIds = emptyList(),
            autoSkippedIds = emptyList(),
            speakerId = null,
            lastSpeechQueue = emptyList(),
            lastSpeechIndex = 0,
            afterLastSpeech = null,
            lastSpeechReturnPhase = null,
            lastSpeechReturnSpeakerId = null,
            lastSpeechSourcePhase = null,
        )
        return nextSpeakerState(fresh)
    }

    /** Ищет следующего говорящего, сжигая одноразовый пропуск речи за фолы. */
    private fun nextSpeakerState(state: GameState): GameState {
        var st = state
        while (true) {
            val queue = st.speechQueue()
            val candidate = queue.firstOrNull() ?: return st.copy(speakerId = null)
            if (candidate.speechSkipPending) {
                st = st.copy(
                    players = st.players.map {
                        if (it.id == candidate.id) it.copy(speechSkipPending = false) else it
                    },
                    spokenIds = st.spokenIds + candidate.id,
                    autoSkippedIds = st.autoSkippedIds + candidate.id,
                    log = st.log + LogEntry("log_skip_speech", listOf(candidate.name)),
                )
                continue
            }
            return st.copy(speakerId = candidate.id)
        }
    }

    /** Возвращает к предыдущему живому говорящему в текущем круге, восстанавливая автопропуски. */
    private fun stepBackInRound(state: GameState): GameState {
        var st = state
        val skipAt = st.setup.foulsToSkipSpeech
        while (st.spokenIds.isNotEmpty()) {
            val prevId = st.spokenIds.last()
            val remaining = st.spokenIds.dropLast(1)
            val prev = st.playerOrNull(prevId)
            if (prevId in st.autoSkippedIds) {
                val restoredPlayers = if (prev != null && prev.alive && skipAt > 0 && prev.fouls >= skipAt) {
                    st.players.map { if (it.id == prevId) it.copy(speechSkipPending = true) else it }
                } else st.players
                st = st.copy(
                    players = restoredPlayers,
                    spokenIds = remaining,
                    autoSkippedIds = st.autoSkippedIds - prevId,
                )
                continue
            }
            if (prev == null || !prev.alive) {
                st = st.copy(spokenIds = remaining)
                continue
            }
            return st.copy(spokenIds = remaining, speakerId = prevId)
        }
        return st.copy(speakerId = null)
    }

    /** К предыдущему шагу из фазы речей (или назад к знакомству / утру). */
    fun speechBack() {
        when (s.phase) {
            Phase.INTRO_DAY -> {
                val stepped = stepBackInRound(s)
                s = if (stepped.speakerId != null) {
                    stepped
                } else {
                    s.copy(
                        phase = Phase.INTRO_NIGHT,
                        introStepIndex = (s.introSteps.size - 1).coerceAtLeast(0),
                        speakerId = null,
                        spokenIds = emptyList(),
                        autoSkippedIds = emptyList(),
                    )
                }
            }
            Phase.DAY -> {
                val stepped = stepBackInRound(s)
                s = if (stepped.speakerId != null) {
                    stepped
                } else {
                    s.copy(
                        phase = Phase.MORNING,
                        dayNumber = (s.dayNumber - 1).coerceAtLeast(0),
                        speakerId = null,
                        spokenIds = emptyList(),
                        autoSkippedIds = emptyList(),
                    )
                }
            }
            Phase.LAST_SPEECH -> lastSpeechBack()
            else -> Unit
        }
    }

    private fun advancePhaseAfterSpeeches(st: GameState): GameState = when (st.phase) {
        Phase.INTRO_DAY -> beginNight(st)
        // Круг закрыт: если никого не выставили — голосовать не за кого, сразу ночь.
        Phase.DAY -> if (st.candidates.isEmpty()) {
            beginNight(st.copy(log = st.log + LogEntry("log_no_nominations")))
        } else {
            st.copy(phase = Phase.VOTE, votes = st.candidates.associateWith { 0 })
        }
        Phase.LAST_SPEECH -> st
        else -> st
    }

    /** Речь закончена — передаём слово дальше, а если круг закрыт, идём в следующую фазу. */
    fun finishSpeech() {
        if (s.phase == Phase.LAST_SPEECH) {
            finishLastSpeech()
            return
        }
        val speaker = s.speakerId
        var st = if (speaker != null) {
            nextSpeakerState(s.copy(spokenIds = s.spokenIds + speaker))
        } else {
            s
        }
        s = if (st.speakerId == null) {
            advancePhaseAfterSpeeches(st)
        } else {
            st
        }
    }

    fun skipSpeaker() = finishSpeech()

    // ------------------------------------------------------------- ночь
    private fun beginNight(base: GameState = s): GameState {
        val number = base.nightNumber + 1
        // Промах первой ночи, назначенный в настройках, не надо переспрашивать у ведущего.
        val plannedMiss = number == 1 && base.setup.firstNightMiss
        val lines = buildList {
            add(LogEntry("log_night", listOf(number)))
            if (plannedMiss) add(LogEntry("log_planned_miss"))
        }
        return base.copy(
            phase = Phase.NIGHT,
            nightNumber = number,
            nightStepIndex = 0,
            night = NightActions(mafiaMissed = plannedMiss),
            lastNight = NightOutcome(),
            firstNightMissDecided = plannedMiss,
            lastSpeechQueue = emptyList(),
            lastSpeechIndex = 0,
            afterLastSpeech = null,
            lastSpeechReturnPhase = null,
            lastSpeechReturnSpeakerId = null,
            lastSpeechSourcePhase = null,
            log = base.log + lines,
        )
    }

    fun goToNight() {
        s = beginNight()
    }

    fun setFirstNightMiss(miss: Boolean) {
        s = s.copy(
            night = s.night.copy(mafiaMissed = miss),
            firstNightMissDecided = true,
            log = if (miss) s.log + LogEntry("log_miss") else s.log,
        )
    }

    fun chooseNightTarget(role: Role, targetId: Int?) {
        val n = s.night
        val updated = when (role) {
            Role.BUTTERFLY -> n.copy(butterflyTarget = targetId)
            Role.MAFIA -> n.copy(mafiaTarget = targetId)
            Role.DON -> n.copy(donCheck = targetId)
            Role.DOCTOR -> n.copy(doctorTarget = targetId)
            Role.SHERIFF -> n.copy(sheriffCheck = targetId)
            Role.MANIAC -> n.copy(maniacTarget = targetId)
            else -> n
        }
        s = s.copy(night = updated)
    }

    /** Заблокирован ли этот игрок бабочкой (бабочка ходит первой, поэтому известно сразу). */
    fun isBlocked(playerId: Int?): Boolean =
        playerId != null && s.night.butterflyTarget == playerId && s.aliveHolders(Role.BUTTERFLY).isNotEmpty()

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
        if (s.nightNumber == 1) {
            val base = s.copy(
                phase = Phase.INTRO_DAY,
                nightNumber = 0,
                night = NightActions(),
                firstNightMissDecided = false,
            )
            val stepped = stepBackInRound(base)
            s = if (stepped.speakerId != null) stepped else base
        } else if (s.nightNumber > 1) {
            val votedId = s.lastVotedOutId
            val restoredPlayers = if (votedId != null) {
                s.players.map {
                    if (it.id == votedId && it.deathReasonKey == "death_vote" && it.deathDay == s.dayNumber) {
                        it.copy(alive = true, deathReasonKey = null, deathDay = 0)
                    } else it
                }
            } else s.players
            val base = s.copy(
                players = restoredPlayers,
                nightNumber = (s.nightNumber - 1).coerceAtLeast(0),
                night = NightActions(),
                firstNightMissDecided = false,
                lastVotedOutId = null,
                winner = null,
            )
            s = if (base.votes.isNotEmpty()) {
                base.copy(phase = Phase.VOTE)
            } else {
                val stepped = stepBackInRound(base.copy(phase = Phase.DAY))
                if (stepped.speakerId != null) stepped else base.copy(phase = Phase.DAY)
            }
        }
    }

    private fun resolveNight(): GameState {
        val n = s.night
        val blocked = n.butterflyTarget?.takeIf { s.aliveHolders(Role.BUTTERFLY).isNotEmpty() }

        val doctorAlive = s.aliveHolders(Role.DOCTOR).firstOrNull()
        val doctorWorks = doctorAlive != null && doctorAlive.id != blocked
        val healed = if (doctorWorks) n.doctorTarget else null

        // Мафия стреляет коллективно: блокировка гасит выстрел, только если
        // заблокирован единственный оставшийся чёрный.
        val blackAlive = s.aliveBlack
        val mafiaBlocked = blocked != null && blackAlive.size == 1 && blackAlive.first().id == blocked
        val mafiaShoots = !n.mafiaMissed && !mafiaBlocked && n.mafiaTarget != null

        val maniacAlive = s.aliveHolders(Role.MANIAC).firstOrNull()
        val maniacWorks = maniacAlive != null && maniacAlive.id != blocked && n.maniacTarget != null

        val killed = LinkedHashSet<Int>()
        if (mafiaShoots && n.mafiaTarget != healed) killed += n.mafiaTarget!!
        if (maniacWorks && n.maniacTarget != healed) killed += n.maniacTarget!!

        val sheriffAlive = s.aliveHolders(Role.SHERIFF).firstOrNull()
        val sheriffWorks = sheriffAlive != null && sheriffAlive.id != blocked && n.sheriffCheck != null
        val sheriffResult = if (sheriffWorks) {
            val target = s.player(n.sheriffCheck!!)
            target.id to target.role.checksAs
        } else null

        val donFound = n.donCheck != null && s.playerOrNull(n.donCheck)?.role == Role.SHERIFF &&
            s.aliveHolders(Role.DON).firstOrNull()?.id != blocked

        val savedByDoctor = if (healed != null &&
            ((mafiaShoots && n.mafiaTarget == healed) || (maniacWorks && n.maniacTarget == healed))
        ) healed else null

        val players = s.players.map {
            if (it.id in killed) {
                it.copy(alive = false, deathReasonKey = "death_night", deathDay = s.nightNumber)
            } else {
                it
            }
        }

        val lines = ArrayList<LogEntry>()
        if (blocked != null) lines += LogEntry("log_blocked", listOf(s.player(blocked).name))
        lines += if (killed.isEmpty()) {
            LogEntry("log_no_victims", listOf(s.nightNumber))
        } else {
            LogEntry(
                "log_killed",
                listOf(s.nightNumber, killed.joinToString { s.player(it).name }),
            )
        }

        val newState = s.copy(
            players = players,
            phase = Phase.MORNING,
            lastNight = NightOutcome(
                killed = killed.toList(),
                savedByDoctor = savedByDoctor,
                blocked = blocked,
                sheriffResult = sheriffResult,
                donFoundSheriff = donFound,
            ),
            log = s.log + lines,
        )
        // Если ночью кто-то погиб — сначала показываем утро (и затем последние речи),
        // даже если партия уже математически завершилась.
        return if (killed.isNotEmpty()) {
            val (_, winner) = checkWinState(newState)
            newState.copy(winner = winner)
        } else {
            withWinCheck(newState)
        }
    }

    /** Назад с экрана утра: возвращает в последний шаг ночи и оживляет ночных жертв. */
    fun morningBack() {
        if (s.phase != Phase.MORNING) return
        val killedIds = s.lastNight.killed.toSet()
        val restoredPlayers = s.players.map {
            if (it.id in killedIds && it.deathReasonKey == "death_night" && it.deathDay == s.nightNumber) {
                it.copy(alive = true, deathReasonKey = null, deathDay = 0)
            } else it
        }
        val restored = s.copy(
            players = restoredPlayers,
            phase = Phase.NIGHT,
            lastNight = NightOutcome(),
            winner = null,
        )
        s = restored.copy(nightStepIndex = (restored.nightSteps.size - 1).coerceAtLeast(0))
    }

    // ------------------------------------------------------------- день
    private fun beginDay(base: GameState = s): GameState = startSpeechRound(
        Phase.DAY,
        base.copy(
            dayNumber = base.dayNumber + 1,
            nominationsBy = emptyMap(),
            votes = emptyMap(),
            lastVotedOutId = null,
            log = base.log + LogEntry("log_day", listOf(base.dayNumber + 1)),
        ),
    )

    fun startDay() {
        if (s.phase == Phase.MORNING && s.lastNight.killed.isNotEmpty()) {
            val (isOver, winner) = checkWinState(s)
            s = s.copy(
                phase = Phase.LAST_SPEECH,
                lastSpeechQueue = s.lastNight.killed,
                lastSpeechIndex = 0,
                speakerId = s.lastNight.killed.first(),
                afterLastSpeech = if (isOver) AfterLastSpeech.GAME_OVER else AfterLastSpeech.START_DAY,
                lastSpeechSourcePhase = Phase.MORNING,
                lastSpeechReturnPhase = null,
                lastSpeechReturnSpeakerId = null,
                winner = winner,
            )
            return
        }
        val (isOver, winner) = checkWinState(s)
        if (isOver) {
            s = enterGameOver(s, winner)
            return
        }
        s = beginDay(s)
    }

    /** Записать, кого выставил игрок. Повторный вызов заменяет прежний выбор. */
    fun nominate(byId: Int, targetId: Int) {
        if (s.nominationsBy[byId] == targetId) return
        s = s.copy(
            nominationsBy = s.nominationsBy + (byId to targetId),
            log = s.log + LogEntry(
                "log_nominate",
                listOf(s.player(byId).name, s.player(targetId).name),
            ),
        )
    }

    /** Игрок передумал: снять его выставление. */
    fun clearNomination(byId: Int) {
        val target = s.nominationsBy[byId] ?: return
        s = s.copy(
            nominationsBy = s.nominationsBy - byId,
            log = s.log + LogEntry(
                "log_nomination_cleared",
                listOf(s.player(byId).name, s.player(target).name),
            ),
        )
    }

    /** Убрать кандидата целиком — вместе со всеми, кто его выставлял. */
    fun cancelNomination(targetId: Int) {
        s = s.copy(nominationsBy = s.nominationsBy.filterValues { it != targetId })
    }

    /** Голосование за игрока, которого никто формально не выставлял (ведущий добавил вручную). */
    fun addVoteCandidate(targetId: Int) {
        if (s.votes.containsKey(targetId)) return
        s = s.copy(votes = s.votes + (targetId to 0))
    }

    // ------------------------------------------------------------- фолы
    fun addFoul(playerId: Int) {
        val p = s.player(playerId)
        if (!p.alive) return
        val origPhase = s.phase
        val origSpeaker = s.speakerId
        val skipAt = s.setup.foulsToSkipSpeech
        val killAt = s.setup.foulsToKill.coerceAtLeast(1)
        val fouls = p.fouls + 1
        var updated = p.copy(fouls = fouls)
        val lines = ArrayList<LogEntry>()
        val killedByFoul = fouls >= killAt
        when {
            killedByFoul -> {
                updated = updated.copy(
                    alive = false,
                    speechSkipPending = false,
                    deathReasonKey = "death_fouls",
                    deathDay = s.dayNumber,
                )
                lines += LogEntry("log_foul_out", listOf(p.name, fouls))
            }
            skipAt > 0 && fouls == skipAt -> {
                updated = updated.copy(speechSkipPending = true)
                lines += LogEntry("log_skip_speech_set", listOf(p.name, fouls))
            }
            else -> lines += LogEntry("log_foul_warn", listOf(p.name, fouls))
        }
        var st = s.copy(
            players = s.players.map { if (it.id == playerId) updated else it },
            log = s.log + lines,
        )
        if (!killedByFoul) {
            s = st
            return
        }

        st = st.copy(
            nominationsBy = st.nominationsBy.filterValues { it != playerId } - playerId,
            votes = st.votes - playerId,
        )
        val (isOver, winner) = checkWinState(st)

        if (origPhase == Phase.LAST_SPEECH) {
            s = st.copy(
                lastSpeechQueue = st.lastSpeechQueue + playerId,
                afterLastSpeech = if (isOver) AfterLastSpeech.GAME_OVER else st.afterLastSpeech,
                winner = if (isOver) winner else st.winner,
            )
            return
        }

        if (origPhase == Phase.SETUP || origPhase == Phase.DEAL || origPhase == Phase.GAME_OVER) {
            s = withWinCheck(st)
            return
        }

        // Вычисляем, куда вернуться после последней речи выбывшего по фолам.
        var afterPhase = AfterLastSpeech.RESUME_PHASE
        var returnSpeakerId: Int? = origSpeaker
        if (origPhase == Phase.DAY || origPhase == Phase.INTRO_DAY) {
            if (origSpeaker == playerId) {
                val stepped = nextSpeakerState(st.copy(spokenIds = st.spokenIds + playerId))
                st = stepped.copy(speakerId = playerId)
                if (stepped.speakerId == null) {
                    afterPhase = if (origPhase == Phase.DAY && st.candidates.isNotEmpty()) {
                        AfterLastSpeech.START_VOTE
                    } else {
                        AfterLastSpeech.BEGIN_NIGHT
                    }
                    returnSpeakerId = null
                } else {
                    returnSpeakerId = stepped.speakerId
                }
            }
        }
        if (isOver) {
            afterPhase = AfterLastSpeech.GAME_OVER
        }
        s = st.copy(
            phase = Phase.LAST_SPEECH,
            lastSpeechQueue = listOf(playerId),
            lastSpeechIndex = 0,
            speakerId = playerId,
            afterLastSpeech = afterPhase,
            lastSpeechSourcePhase = origPhase,
            lastSpeechReturnPhase = origPhase,
            lastSpeechReturnSpeakerId = returnSpeakerId,
            winner = if (isOver) winner else st.winner,
        )
    }

    fun removeFoul(playerId: Int) {
        val p = s.player(playerId)
        if (p.fouls == 0) return
        if (!p.alive && p.deathReasonKey != "death_fouls") return
        val skipAt = s.setup.foulsToSkipSpeech
        val killAt = s.setup.foulsToKill.coerceAtLeast(1)
        val fouls = p.fouls - 1
        val revived = !p.alive && p.deathReasonKey == "death_fouls" && fouls < killAt
        val updated = p.copy(
            fouls = fouls,
            speechSkipPending = if (skipAt <= 0 || fouls < skipAt) false else p.speechSkipPending,
            alive = if (revived) true else p.alive,
            deathReasonKey = if (revived) null else p.deathReasonKey,
            deathDay = if (revived) 0 else p.deathDay,
        )
        var st = s.copy(
            players = s.players.map { if (it.id == playerId) updated else it },
            log = s.log + LogEntry("log_foul_removed", listOf(p.name, fouls)),
        )
        if (revived) {
            val (isOver, winner) = checkWinState(st)
            st = st.copy(winner = if (isOver) winner else null)
            if (st.phase == Phase.LAST_SPEECH && playerId in st.lastSpeechQueue) {
                val newQueue = st.lastSpeechQueue.filter { it != playerId }
                if (newQueue.isEmpty()) {
                    val rp = st.lastSpeechReturnPhase ?: Phase.DAY
                    val restoreSpoken = if (rp == Phase.DAY || rp == Phase.INTRO_DAY) {
                        st.spokenIds - playerId
                    } else st.spokenIds
                    val restoreSpeaker = if (rp == Phase.DAY || rp == Phase.INTRO_DAY) {
                        if (playerId in st.spokenIds) playerId else st.lastSpeechReturnSpeakerId
                    } else null
                    st = st.copy(
                        phase = rp,
                        spokenIds = restoreSpoken,
                        speakerId = restoreSpeaker,
                        lastSpeechQueue = emptyList(),
                        lastSpeechIndex = 0,
                        afterLastSpeech = null,
                        lastSpeechReturnPhase = null,
                        lastSpeechReturnSpeakerId = null,
                        lastSpeechSourcePhase = null,
                    )
                } else {
                    val newIdx = st.lastSpeechIndex.coerceIn(0, newQueue.lastIndex)
                    st = st.copy(
                        lastSpeechQueue = newQueue,
                        lastSpeechIndex = newIdx,
                        speakerId = newQueue[newIdx],
                        afterLastSpeech = if (isOver) AfterLastSpeech.GAME_OVER else st.afterLastSpeech,
                    )
                }
            } else if (st.phase == Phase.GAME_OVER && !isOver && st.lastSpeechReturnPhase != null) {
                val rp = st.lastSpeechReturnPhase
                st = st.copy(
                    phase = rp,
                    speakerId = if (rp == Phase.DAY || rp == Phase.INTRO_DAY) playerId else null,
                    spokenIds = if (rp == Phase.DAY || rp == Phase.INTRO_DAY) st.spokenIds - playerId else st.spokenIds,
                )
            }
        }
        s = st
    }

    // ------------------------------------------------------------- последние речи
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
            lastSpeechReturnPhase = null,
            lastSpeechReturnSpeakerId = null,
            lastSpeechSourcePhase = null,
            speakerId = null,
        )
        s = when (s.afterLastSpeech) {
            AfterLastSpeech.GAME_OVER -> enterGameOver(s, s.winner)
            AfterLastSpeech.START_DAY -> beginDay(cleared)
            AfterLastSpeech.START_VOTE -> cleared.copy(
                phase = Phase.VOTE,
                votes = cleared.candidates.associateWith { 0 },
            )
            AfterLastSpeech.BEGIN_NIGHT -> beginNight(cleared)
            AfterLastSpeech.RESUME_PHASE -> {
                val rp = s.lastSpeechReturnPhase ?: Phase.DAY
                if (rp == Phase.DAY || rp == Phase.INTRO_DAY) {
                    val retSpeaker = s.lastSpeechReturnSpeakerId?.takeIf { s.playerOrNull(it)?.alive == true }
                    val base = cleared.copy(phase = rp, speakerId = retSpeaker)
                    if (retSpeaker != null) base else nextSpeakerState(base)
                } else {
                    cleared.copy(phase = rp)
                }
            }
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
                    lastSpeechReturnPhase = null,
                    lastSpeechReturnSpeakerId = null,
                    lastSpeechSourcePhase = null,
                    speakerId = null,
                )
            }
            Phase.VOTE -> {
                val votedId = s.lastVotedOutId
                val restoredPlayers = if (votedId != null) {
                    s.players.map {
                        if (it.id == votedId && it.deathReasonKey == "death_vote" && it.deathDay == s.dayNumber) {
                            it.copy(alive = true, deathReasonKey = null, deathDay = 0)
                        } else it
                    }
                } else s.players
                s = s.copy(
                    players = restoredPlayers,
                    phase = Phase.VOTE,
                    lastSpeechQueue = emptyList(),
                    lastSpeechIndex = 0,
                    afterLastSpeech = null,
                    lastSpeechReturnPhase = null,
                    lastSpeechReturnSpeakerId = null,
                    lastSpeechSourcePhase = null,
                    lastVotedOutId = null,
                    speakerId = null,
                    winner = null,
                )
            }
            else -> {
                val rp = s.lastSpeechReturnPhase ?: return
                val retSpeaker = s.lastSpeechReturnSpeakerId?.takeIf { s.playerOrNull(it)?.alive == true }
                s = s.copy(
                    phase = rp,
                    speakerId = if (rp == Phase.DAY || rp == Phase.INTRO_DAY) retSpeaker else null,
                    lastSpeechQueue = emptyList(),
                    lastSpeechIndex = 0,
                    afterLastSpeech = null,
                    lastSpeechReturnPhase = null,
                    lastSpeechReturnSpeakerId = null,
                    lastSpeechSourcePhase = null,
                )
            }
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

    // ------------------------------------------------------------- голосование
    fun voteBack() {
        if (s.phase != Phase.VOTE) return
        val base = s.copy(phase = Phase.DAY)
        val stepped = stepBackInRound(base)
        s = if (stepped.speakerId != null) stepped else base
    }

    fun setVote(candidateId: Int, count: Int) {
        s = s.copy(votes = s.votes + (candidateId to count.coerceAtLeast(0)))
    }

    val voteLeaders: List<Int>
        get() {
            val aliveVotes = s.votes.filterKeys { s.player(it).alive }
            val max = aliveVotes.values.maxOrNull() ?: return emptyList()
            if (max <= 0) return emptyList()
            return aliveVotes.filterValues { it == max }.keys.toList()
        }

    fun eliminate(playerId: Int) {
        val p = s.player(playerId)
        val st = s.copy(
            players = s.players.map {
                if (it.id == playerId) {
                    it.copy(alive = false, deathReasonKey = "death_vote", deathDay = s.dayNumber)
                } else {
                    it
                }
            },
            log = s.log + LogEntry("log_vote_out", listOf(p.name, p.role.titleKey)),
        )
        val (isOver, winner) = checkWinState(st)
        s = st.copy(
            phase = Phase.LAST_SPEECH,
            lastSpeechQueue = listOf(playerId),
            lastSpeechIndex = 0,
            speakerId = playerId,
            afterLastSpeech = if (isOver) AfterLastSpeech.GAME_OVER else AfterLastSpeech.BEGIN_NIGHT,
            lastSpeechSourcePhase = Phase.VOTE,
            lastSpeechReturnPhase = Phase.VOTE,
            lastSpeechReturnSpeakerId = null,
            lastVotedOutId = playerId,
            winner = winner,
        )
    }

    fun skipVote() {
        val checked = withWinCheck(s.copy(log = s.log + LogEntry("log_vote_nobody")))
        s = if (checked.phase == Phase.GAME_OVER) checked else beginNight(checked)
    }

    // ------------------------------------------------------------- победа
    private fun checkWinState(state: GameState): Pair<Boolean, Faction?> {
        val alive = state.players.filter { it.alive }
        val black = alive.count { it.role.isBlack }
        val maniac = alive.count { it.role == Role.MANIAC }
        val red = alive.size - black - maniac
        val winner = when {
            red > 0 && black == 0 && maniac == 0 -> Faction.RED
            black == 0 && maniac > 0 && alive.size <= 2 -> Faction.MANIAC
            black > 0 && (if (maniac > 0) black > red + maniac else black >= red) -> Faction.BLACK
            else -> null
        }
        val isOver = winner != null || alive.isEmpty()
        return isOver to winner
    }

    private fun enterGameOver(state: GameState, winner: Faction?): GameState {
        val log = if (winner != null && state.log.lastOrNull()?.key != winnerKey(winner)) {
            state.log + LogEntry(winnerKey(winner))
        } else {
            state.log
        }
        return state.copy(
            phase = Phase.GAME_OVER,
            winner = winner,
            log = log,
        )
    }

    private fun withWinCheck(state: GameState): GameState {
        val (isOver, winner) = checkWinState(state)
        return if (isOver) enterGameOver(state, winner) else state
    }

    /** Прервать партию и вернуться к настройкам, сохранив стол (случайный «старт» — не приговор). */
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
