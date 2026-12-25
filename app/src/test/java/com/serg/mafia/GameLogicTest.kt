package com.serg.mafia

import androidx.lifecycle.SavedStateHandle
import com.serg.mafia.model.CountdownTimer
import com.serg.mafia.model.Faction
import com.serg.mafia.model.FiimRules
import com.serg.mafia.model.FirstNightStep
import com.serg.mafia.model.GameViewModel
import com.serg.mafia.model.NightStepRole
import com.serg.mafia.model.Phase
import com.serg.mafia.model.Role
import com.serg.mafia.model.Setup
import com.serg.mafia.model.isRaiseForbidden
import com.serg.mafia.ui.ErrorRed
import com.serg.mafia.ui.Ink
import com.serg.mafia.ui.Surface1
import com.serg.mafia.ui.Surface2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Повний набір тестів для офіційних правил ФІІМ (редакція від 1 лютого 2026 р.). */
class GameLogicTest {

    private fun game(): GameViewModel = GameViewModel().apply {
        startDeal()
    }

    private fun GameViewModel.finishDeal() {
        repeat(s.players.size) { dealNext() }
    }

    private fun GameViewModel.finishFirstNight() {
        while (s.phase == Phase.FIRST_NIGHT) firstNightNext()
    }

    private fun GameViewModel.finishDaySpeeches() {
        var guard = 0
        while (s.phase == Phase.DAY && guard++ < 30) finishSpeech()
    }

    private fun GameViewModel.startNight2() {
        finishDeal()
        finishFirstNight()
        finishDaySpeeches()
    }

    @Test
    fun `склад ФІІМ строго 10 гравців 6 мирних 1 шериф 2 мафії 1 дон`() {
        val setup = Setup()
        assertEquals(10, setup.playerCount)
        assertEquals(6, setup.roleCounts[Role.CIVILIAN])
        assertEquals(1, setup.roleCounts[Role.SHERIFF])
        assertEquals(2, setup.roleCounts[Role.MAFIA])
        assertEquals(1, setup.roleCounts[Role.DON])

        val vm = game()
        val counts = vm.s.players.groupingBy { it.role }.eachCount()
        assertEquals(setup.roleCounts, counts)
    }

    @Test
    fun `перша ніч складається з договірки 60 с шерифа 10 с та вільної посадки 30 с`() {
        val vm = game()
        vm.finishDeal()
        assertEquals(Phase.FIRST_NIGHT, vm.s.phase)
        assertEquals(
            listOf(FirstNightStep.MAFIA_INTRO, FirstNightStep.SHERIFF_MARK, FirstNightStep.FREE_SEATING),
            vm.s.firstNightSteps,
        )
        assertEquals(60, FirstNightStep.MAFIA_INTRO.timerSeconds)
        assertEquals(10, FirstNightStep.SHERIFF_MARK.timerSeconds)
        assertEquals(30, FirstNightStep.FREE_SEATING.timerSeconds)

        vm.finishFirstNight()
        assertEquals(Phase.DAY, vm.s.phase)
        assertEquals(1, vm.s.dayNumber)
        assertEquals(0, vm.s.speakerId)
    }

    @Test
    fun `день 1 з однією кандидатурою переходить у ніч без голосування`() {
        val vm = game()
        vm.finishDeal(); vm.finishFirstNight()
        val s0 = vm.s.speakerId!!
        val target = vm.s.players.first { it.id != s0 }
        vm.nominate(s0, target.id)
        // Дублікат виставлення ігнорується
        val s1 = vm.s.players.first { it.id != s0 && it.id != target.id }
        vm.nominate(s1.id, target.id)
        assertEquals(1, vm.s.nominations.size)

        vm.finishDaySpeeches()
        assertEquals(Phase.NIGHT, vm.s.phase)
        assertEquals(2, vm.s.nightNumber)
    }

    @Test
    fun `перестрілка потім повторна нічия та підйом двох кандидатів`() {
        val vm = game()
        vm.finishDeal(); vm.finishFirstNight()
        val c1 = vm.s.players[1].id
        val c2 = vm.s.players[2].id
        vm.nominate(0, c1)
        vm.nominate(3, c2)
        vm.finishDaySpeeches()
        assertEquals(Phase.VOTE, vm.s.phase)
        assertEquals(listOf(c1, c2), vm.s.voteCandidates)

        // Перша нічия 5-5 -> перестрілка по 30 с
        vm.setVote(c1, 5)
        vm.setVote(c2, 5)
        vm.submitVote()
        assertEquals(Phase.REVOTE_SPEECH, vm.s.phase)
        assertEquals(c1, vm.s.speakerId)
        vm.finishRevoteSpeech()
        assertEquals(c2, vm.s.speakerId)
        vm.finishRevoteSpeech()
        assertEquals(Phase.VOTE, vm.s.phase)

        // Повторна нічия 5-5 між тими самими -> RAISE_VOTE
        vm.setVote(c1, 5)
        vm.setVote(c2, 5)
        vm.submitVote()
        assertEquals(Phase.RAISE_VOTE, vm.s.phase)

        // Більшість (6 з 10) за підйом -> виходять обидва з останнім словом
        vm.setRaiseVotesFor(6)
        vm.submitRaiseVote()
        assertEquals(Phase.LAST_SPEECH, vm.s.phase)
        assertEquals(listOf(c1, c2), vm.s.lastSpeechQueue)
        assertFalse(vm.s.player(c1).alive)
        assertFalse(vm.s.player(c2).alive)
        vm.finishLastSpeech()
        assertEquals(c2, vm.s.speakerId)
        vm.finishLastSpeech()
        assertEquals(Phase.NIGHT, vm.s.phase)
    }

    @Test
    fun `заборона підйому всіх гравців або 3 при 9`() {
        assertTrue(isRaiseForbidden(aliveCount = 10, tiedCount = 10))
        assertTrue(isRaiseForbidden(aliveCount = 9, tiedCount = 3))
        assertTrue(isRaiseForbidden(aliveCount = 4, tiedCount = 4))
        assertFalse(isRaiseForbidden(aliveCount = 10, tiedCount = 2))
        assertFalse(isRaiseForbidden(aliveCount = 9, tiedCount = 2))
        assertFalse(isRaiseForbidden(aliveCount = 4, tiedCount = 2))
    }

    @Test
    fun `непоголосовані голоси можна віддати останньому кандидату`() {
        val vm = game()
        vm.finishDeal(); vm.finishFirstNight()
        vm.nominate(0, 1)
        vm.nominate(2, 3)
        vm.finishDaySpeeches()
        vm.setVote(1, 4)
        assertEquals(6, vm.uncastVotes)
        vm.assignRemainingVotesToLast()
        assertEquals(0, vm.uncastVotes)
        assertEquals(6, vm.s.votes[3])
    }

    @Test
    fun `найкращий хід доступний у 2-гу ніч і скасовується якщо вибуло 2 гравці в день 1`() {
        // Сценарій 1: 0 вибулих у день 1 -> BEST_MOVE після вбивства
        val vm1 = game()
        vm1.startNight2()
        assertEquals(Phase.NIGHT, vm1.s.phase)
        assertEquals(2, vm1.s.nightNumber)
        val victim = vm1.s.players.first { it.role == Role.CIVILIAN }
        vm1.chooseNightTarget(NightStepRole.MAFIA_SHOOT, victim.id)
        repeat(vm1.s.nightSteps.size) { vm1.nightNext() }
        assertEquals(Phase.BEST_MOVE, vm1.s.phase)
        assertEquals(victim.id, vm1.s.bestMovePlayerId)

        val blacks = vm1.s.players.filter { it.role.isBlack }
        blacks.forEach { vm1.toggleBestMovePick(it.id) }
        // Не більше 3 номерів
        val extra = vm1.s.players.first { !it.role.isBlack && it.id != victim.id }
        vm1.toggleBestMovePick(extra.id)
        assertEquals(3, vm1.s.bestMovePicks.size)
        assertEquals(3, vm1.s.bestMoveBlackHits)

        vm1.finishBestMove()
        assertEquals(Phase.MORNING, vm1.s.phase)
        vm1.startDay()
        assertEquals(Phase.LAST_SPEECH, vm1.s.phase)
        vm1.finishLastSpeech()
        assertEquals(Phase.DAY, vm1.s.phase)

        // Сценарій 2: 2 гравці вибули в день 1 -> без BEST_MOVE
        val vm2 = game()
        vm2.finishDeal(); vm2.finishFirstNight()
        vm2.nominate(0, 1)
        vm2.nominate(2, 3)
        vm2.finishDaySpeeches()
        vm2.setVote(1, 5); vm2.setVote(3, 5); vm2.submitVote()
        vm2.finishRevoteSpeech(); vm2.finishRevoteSpeech()
        vm2.setVote(1, 5); vm2.setVote(3, 5); vm2.submitVote()
        vm2.setRaiseVotesFor(6); vm2.submitRaiseVote()
        vm2.finishLastSpeech(); vm2.finishLastSpeech()
        assertEquals(2, vm2.s.removedBeforeNight2)
        val v2 = vm2.s.alivePlayers.first { it.role == Role.CIVILIAN }
        vm2.chooseNightTarget(NightStepRole.MAFIA_SHOOT, v2.id)
        repeat(vm2.s.nightSteps.size) { vm2.nightNext() }
        assertEquals(Phase.MORNING, vm2.s.phase)
    }

    @Test
    fun `фоли ФІІМ 3 пропуск або 30 с при 3-4 живих та 4 вилучення без останнього слова і скасування голосування`() {
        val vm = game()
        vm.finishDeal(); vm.finishFirstNight()
        val p0 = vm.s.players[0]
        val p1 = vm.s.players[1]
        vm.nominate(p0.id, p1.id)
        vm.nominate(p1.id, 2)
        // 3 фоли p1 -> пропустить наступну промову
        repeat(3) { vm.addFoul(p1.id) }
        assertTrue(vm.s.player(p1.id).speechSkipPending)
        vm.finishSpeech()
        assertEquals(p1.id, vm.s.speakerId)
        assertTrue(vm.s.currentSpeakerSkippedForFoul)
        assertFalse(vm.s.currentSpeakerReduced)

        // 4-й фол p2 -> негайне вилучення без останнього слова, голосування дня скасовується!
        val p2 = vm.s.players[2]
        repeat(4) { vm.addFoul(p2.id) }
        assertFalse(vm.s.player(p2.id).alive)
        assertEquals("death_fouls", vm.s.player(p2.id).deathReasonKey)
        assertEquals(Phase.DAY, vm.s.phase)
        assertEquals(1, vm.s.skipVotesRemaining)

        // Наприкінці дня голосування пропускається -> одразу ніч 2
        vm.finishDaySpeeches()
        assertEquals(Phase.NIGHT, vm.s.phase)
        assertEquals(2, vm.s.nightNumber)
        assertEquals(0, vm.s.skipVotesRemaining)
    }

    @Test
    fun `три ночі поспіль без вибування дають нічию`() {
        val vm = game()
        vm.startNight2()
        // Ніч 2: промах
        vm.setMafiaMiss(true)
        repeat(vm.s.nightSteps.size) { vm.nightNext() }
        assertEquals(1, vm.s.idleNightCount)
        assertEquals(Phase.MORNING, vm.s.phase)
        vm.startDay()
        vm.finishDaySpeeches() // без виставлень -> Ніч 3

        // Ніч 3: промах
        vm.setMafiaMiss(true)
        repeat(vm.s.nightSteps.size) { vm.nightNext() }
        assertEquals(2, vm.s.idleNightCount)
        vm.startDay()
        vm.finishDaySpeeches() // без виставлень -> Ніч 4

        // Ніч 4: промах -> НІЧИЯ!
        vm.setMafiaMiss(true)
        repeat(vm.s.nightSteps.size) { vm.nightNext() }
        assertEquals(Phase.GAME_OVER, vm.s.phase)
        assertTrue(vm.s.isDraw)
        assertNull(vm.s.winner)
    }

    @Test
    fun `переможне голосування залишає останнє слово перед GAME_OVER`() {
        val vm = game()
        vm.finishDeal(); vm.finishFirstNight()
        val blacks = vm.s.players.filter { it.role.isBlack }
        // Залишаємо 1 чорного та 4 червоних (виводимо 2 чорних через DQ/голосування)
        vm.disqualifyPlayer(blacks[0].id)
        vm.disqualifyPlayer(blacks[1].id)
        // Виставляємо останнього чорного на голосування на день 3 (після пропущених голосувань)
        var guard = 0
        while (vm.s.phase != Phase.VOTE && guard++ < 40) {
            if (vm.s.phase == Phase.DAY) {
                val speaker = vm.s.speakerId!!
                if (speaker != blacks[2].id && vm.s.nominatedBy(blacks[2].id) == null) {
                    vm.nominate(speaker, blacks[2].id)
                }
                vm.finishSpeech()
            } else if (vm.s.phase == Phase.NIGHT) {
                vm.setMafiaMiss(true)
                repeat(vm.s.nightSteps.size) { vm.nightNext() }
            } else if (vm.s.phase == Phase.MORNING) {
                vm.startDay()
            }
        }
        assertEquals(Phase.VOTE, vm.s.phase)
        vm.setVote(blacks[2].id, 8)
        vm.submitVote()
        assertEquals(Phase.LAST_SPEECH, vm.s.phase)
        assertEquals(Faction.RED, vm.s.winner)
        vm.finishLastSpeech()
        assertEquals(Phase.GAME_OVER, vm.s.phase)
        vm.gameOverBack()
        assertEquals(Phase.LAST_SPEECH, vm.s.phase)
    }

    @Test
    fun `ППК миттєво завершує гру перемогою суперників`() {
        val vm = game()
        vm.finishDeal(); vm.finishFirstNight()
        vm.awardOppositeTeamVictory(Faction.RED)
        assertEquals(Phase.GAME_OVER, vm.s.phase)
        assertEquals(Faction.BLACK, vm.s.winner)
        assertTrue(vm.s.ppkReason)
    }

    @Test
    fun `крок назад працює на всіх основних етапах`() {
        val vm = game()
        vm.dealNext()
        vm.dealBack()
        assertEquals(0, vm.s.dealIndex)

        vm.finishDeal()
        vm.firstNightNext()
        vm.firstNightBack()
        assertEquals(0, vm.s.firstNightStepIndex)

        vm.finishFirstNight()
        val s0 = vm.s.speakerId!!
        vm.finishSpeech()
        vm.speechBack()
        assertEquals(s0, vm.s.speakerId)
        vm.speechBack()
        assertEquals(Phase.FIRST_NIGHT, vm.s.phase)

        vm.firstNightNext()
        val victim = vm.s.players.first { it.role == Role.CIVILIAN }
        vm.finishDaySpeeches()
        vm.chooseNightTarget(NightStepRole.MAFIA_SHOOT, victim.id)
        repeat(vm.s.nightSteps.size) { vm.nightNext() }
        assertEquals(Phase.BEST_MOVE, vm.s.phase)
        vm.bestMoveBack()
        assertEquals(Phase.NIGHT, vm.s.phase)
        assertTrue(vm.s.player(victim.id).alive)
    }

    @Test
    fun `стан гри зберігається в SavedStateHandle`() {
        val handle = SavedStateHandle()
        val vm1 = GameViewModel(handle).apply {
            startDeal()
            dealNext()
            addFoul(s.players[0].id)
            addFoul(s.players[0].id)
        }
        val vm2 = GameViewModel(handle)
        assertEquals(vm1.s.phase, vm2.s.phase)
        assertEquals(vm1.s.dealIndex, vm2.s.dealIndex)
        assertEquals(2, vm2.s.player(vm2.s.players[0].id).fouls)
    }

    @Test
    fun `таймер коректно стартує і зупиняється`() {
        var now = 1000L
        var done = false
        val timer = CountdownTimer(FiimRules.BEST_MOVE_SECONDS, clock = { now }, onFinished = { done = true })
        timer.start()
        now += 20_000L
        assertTrue(timer.tick())
        assertEquals(0, timer.remainingSeconds)
        assertTrue(done)
    }

    @Test
    fun `екрани з таємними ролями вимагають FLAG_SECURE`() {
        assertTrue(SecurityUtils.isSecureScreen(Phase.DEAL, cheatOpen = false))
        assertTrue(SecurityUtils.isSecureScreen(Phase.FIRST_NIGHT, cheatOpen = false))
        assertTrue(SecurityUtils.isSecureScreen(Phase.NIGHT, cheatOpen = false))
        assertFalse(SecurityUtils.isSecureScreen(Phase.DAY, cheatOpen = false))
        assertFalse(SecurityUtils.isSecureScreen(Phase.VOTE, cheatOpen = false))
        assertFalse(SecurityUtils.isSecureScreen(Phase.LAST_SPEECH, cheatOpen = false))
        assertTrue(SecurityUtils.isSecureScreen(Phase.DAY, cheatOpen = true))
    }

    @Test
    fun `контраст ErrorRed не нижче WCAG AA 4_5 до 1`() {
        fun lum(c: androidx.compose.ui.graphics.Color): Double {
            fun ch(v: Float): Double {
                val d = v.toDouble()
                return if (d <= 0.03928) d / 12.92 else Math.pow((d + 0.055) / 1.055, 2.4)
            }
            return 0.2126 * ch(c.red) + 0.7152 * ch(c.green) + 0.0722 * ch(c.blue)
        }
        fun ratio(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color): Double {
            val l1 = lum(a); val l2 = lum(b)
            return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05)
        }
        assertTrue(ratio(ErrorRed, Ink) >= 4.5)
        assertTrue(ratio(ErrorRed, Surface1) >= 4.5)
        assertTrue(ratio(ErrorRed, Surface2) >= 4.5)
    }

    @Test
    fun `сума голосів не може перевищувати кількість живих гравців`() {
        val vm = game()
        vm.finishDeal(); vm.finishFirstNight()
        vm.nominate(0, 1)
        vm.nominate(2, 3)
        vm.finishDaySpeeches()
        assertEquals(Phase.VOTE, vm.s.phase)

        vm.setVote(1, 7)
        assertEquals(7, vm.s.votes[1])
        assertEquals(3, vm.uncastVotes)

        // Спроба поставити 6 на другого кандидата має обрізатися до 3
        vm.setVote(3, 6)
        assertEquals(3, vm.s.votes[3])
        assertEquals(10, vm.totalCastVotes)
        assertEquals(0, vm.uncastVotes)

        // Збільшення першого кандидата при 0 залишку нічого не міняє
        vm.setVote(1, 8)
        assertEquals(7, vm.s.votes[1])
        assertEquals(10, vm.totalCastVotes)
    }

    @Test
    fun `початок кожного дня зсувається від фактичного першого мовця попереднього дня (§4_3_2)`() {
        val vm = game()
        vm.finishDeal(); vm.finishFirstNight()
        // День 1: починає №1 (id=0)
        assertEquals(0, vm.s.speakerId)
        // Вилучаємо №2 (id=1) за 4-й фол до дня 2
        vm.disqualifyPlayer(1)
        vm.finishDaySpeeches() // голосування пропущено -> ніч 2
        vm.setMafiaMiss(true)
        repeat(vm.s.nightSteps.size) { vm.nightNext() }
        vm.startDay()
        // День 2: №2 мертвий, тож починає №3 (id=2)
        assertEquals(2, vm.s.speakerId)
        vm.finishDaySpeeches() // ніч 3
        vm.setMafiaMiss(true)
        repeat(vm.s.nightSteps.size) { vm.nightNext() }
        vm.startDay()
        // День 3: має починати №4 (id=3), а не №3 знову!
        assertEquals(3, vm.s.speakerId)
    }

    @Test
    fun `лог партії починається з усіх 10 ролей і фіксує перевірки та голосування`() {
        val vm = game()
        val roleLines = vm.s.log.filter { it.key == "log_deal_role" }
        assertEquals(10, roleLines.size)

        vm.finishDeal(); vm.finishFirstNight()
        val civ = vm.s.alivePlayers.filter { it.role == Role.CIVILIAN }
        val nom1 = vm.s.alivePlayers.first { it.id != civ[0].id }
        val nom2 = vm.s.alivePlayers.first { it.id != civ[1].id && it.id != nom1.id }
        vm.nominate(nom1.id, civ[0].id)
        vm.nominate(nom2.id, civ[1].id)
        vm.finishDaySpeeches()
        vm.setVote(civ[0].id, 6); vm.setVote(civ[1].id, 4); vm.submitVote()
        assertTrue(vm.s.log.any { it.key == "log_vote_tally" })
        vm.finishLastSpeech()

        val sheriffTarget = vm.s.alivePlayers.first { it.role != Role.SHERIFF }.id
        val donTarget = vm.s.alivePlayers.first { it.role != Role.DON }.id
        vm.setMafiaMiss(true)
        vm.chooseNightTarget(NightStepRole.DON_CHECK, donTarget)
        vm.chooseNightTarget(NightStepRole.SHERIFF_CHECK, sheriffTarget)
        repeat(vm.s.nightSteps.size) { vm.nightNext() }
        assertTrue(vm.s.log.any { it.key == "log_don_found" || it.key == "log_don_miss" })
        assertTrue(vm.s.log.any { it.key == "log_sheriff_check" })
    }

    @Test
    fun `список гравців, історія партій і турнірна таблиця ФІІМ рахуються точно`() {
        val memStore = object : com.serg.mafia.data.MafiaStore {
            var r: List<String> = emptyList()
            var h: List<com.serg.mafia.model.GameRecord> = emptyList()
            override fun loadRoster(): List<String> = r
            override fun saveRoster(names: List<String>) { r = names }
            override fun loadHistory(): List<com.serg.mafia.model.GameRecord> = h
            override fun saveHistory(records: List<com.serg.mafia.model.GameRecord>) { h = records }
        }
        val vm = GameViewModel(store = memStore)
        vm.selectPlayerForSeat(0, "Аліса")
        vm.selectPlayerForSeat(1, "Боб")
        assertTrue("Аліса" in vm.roster)
        assertTrue("Боб" in vm.roster)
        vm.startDeal()
        vm.awardOppositeTeamVictory(Faction.RED) // Чорні перемогли (ППК)
        assertEquals(1, vm.history.size)

        // Перевіряємо підрахунок балів ФІІМ:
        // Червоний з НХ (3 чорних = +0.7), DQ (−0.8), ППК (−1.0 блокує дод. бал судді!), компенсація на 4 іграх
        val basePlayers = listOf(
            com.serg.mafia.model.GamePlayerRecord(
                seat = 1, name = "Аліса", role = Role.CIVILIAN, aliveAtEnd = false, fouls = 0,
                killedFirstShootingNight = true, judgeBonus = 0.5,
            ),
            com.serg.mafia.model.GamePlayerRecord(
                seat = 2, name = "Боб", role = Role.DON, aliveAtEnd = true, fouls = 0,
                ppkOffender = true, judgeBonus = 1.0, // має бути заблоковано §8.6.3
            ),
            com.serg.mafia.model.GamePlayerRecord(
                seat = 3, name = "Віка", role = Role.MAFIA, aliveAtEnd = false, fouls = 4,
                removedByFoulOrDq = true,
            ),
        )
        val g1 = com.serg.mafia.model.GameRecord(
            id = "g1", timestampMs = 1L, winner = Faction.BLACK, isDraw = false, ppkReason = false,
            bestMovePlayerName = "Аліса", bestMovePlayerRole = Role.CIVILIAN,
            bestMoveSeats = listOf(2, 3, 4), bestMoveBlackHits = 3,
            players = basePlayers, log = emptyList(),
        )
        // Аліса: 0.3 (поразка) + 0.7 (НХ 3/3) + 0.5 (суддя) = 1.5
        assertEquals(1.5, g1.gameTotalWithoutComp(basePlayers[0]), 1e-6)
        // Боб: 1.3 (перемога чорних) - 1.0 (ППК) + 0.0 (суддя заблоковано!) = 0.3
        assertEquals(0.3, g1.gameTotalWithoutComp(basePlayers[1]), 1e-6)
        // Віка: 1.3 (перемога чорних) - 0.8 (вилучення) = 0.5
        assertEquals(0.5, g1.gameTotalWithoutComp(basePlayers[2]), 1e-6)

        // Чорний гравець не отримує бонус за НХ (§8.2.4)
        val gBlackBm = g1.copy(bestMovePlayerName = "Боб", bestMovePlayerRole = Role.DON)
        assertEquals(0.0, gBlackBm.bestMoveBonus(basePlayers[1]), 1e-6)

        // Нічия: кожен отримує 0.3, але живі за столом отримують малий штраф −0.3 (§8.1.3)
        val drawGame = g1.copy(winner = null, isDraw = true)
        assertEquals(0.0, drawGame.gameTotalWithoutComp(basePlayers[1].copy(ppkOffender = false, judgeBonus = 0.5)), 1e-6)

        // Компенсація Ci (§8.7): 4 гри, 2 вбивства в 1-шу відстрільну ніч при поразці червоних -> B=round(1.6)=2, Ci=0.5, 2*0.5=1.0
        val compGames = List(4) { i ->
            com.serg.mafia.model.GameRecord(
                id = "c$i", timestampMs = i.toLong(), winner = Faction.BLACK, isDraw = false, ppkReason = false,
                players = listOf(
                    com.serg.mafia.model.GamePlayerRecord(
                        seat = 1, name = "Аліса", role = Role.CIVILIAN, aliveAtEnd = i >= 2, fouls = 0,
                        killedFirstShootingNight = i < 2,
                    ),
                ),
                log = emptyList(),
            )
        }
        val standings = com.serg.mafia.model.computeStandings(compGames)
        val alice = standings.first { it.name == "Аліса" }
        assertEquals(1.0, alice.compensationPoints, 1e-6)
        assertEquals(1.2 + 1.0, alice.totalPoints, 1e-6)
    }

    @Test
    fun `дискваліфікація під час останнього слова після вирішального ходу не обриває промову (§7_9)`() {
        val vm = game()
        vm.finishDeal(); vm.finishFirstNight()
        val blacks = vm.s.players.filter { it.role.isBlack }
        vm.disqualifyPlayer(blacks[0].id)
        vm.disqualifyPlayer(blacks[1].id)
        var guard = 0
        while (vm.s.phase != Phase.VOTE && guard++ < 40) {
            if (vm.s.phase == Phase.DAY) {
                val sp = vm.s.speakerId!!
                if (sp != blacks[2].id && vm.s.nominatedBy(blacks[2].id) == null) vm.nominate(sp, blacks[2].id)
                vm.finishSpeech()
            } else if (vm.s.phase == Phase.NIGHT) {
                vm.setMafiaMiss(true); repeat(vm.s.nightSteps.size) { vm.nightNext() }
            } else if (vm.s.phase == Phase.MORNING) {
                vm.startDay()
            }
        }
        vm.setVote(blacks[2].id, vm.s.alivePlayers.size)
        vm.submitVote()
        assertEquals(Phase.LAST_SPEECH, vm.s.phase)
        assertEquals(Faction.RED, vm.s.winner)

        val loudRed = vm.s.alivePlayers.first()
        vm.disqualifyPlayer(loudRed.id)
        // Останнє слово НЕ перервалося, результат не змінився, а гравець отримав DQ!
        assertEquals(Phase.LAST_SPEECH, vm.s.phase)
        assertEquals(Faction.RED, vm.s.winner)
        assertFalse(vm.s.player(loudRed.id).alive)
        assertEquals("death_dq", vm.s.player(loudRed.id).deathReasonKey)
    }

    @Test
    fun `ніч 2+ має вільну посадку і фіксує дії у повітря та проспав`() {
        val vm = game()
        assertEquals(NightStepRole.FREE_SEATING, vm.s.nightSteps.last())
        assertEquals(4, vm.s.nightSteps.size)

        vm.finishDeal(); vm.finishFirstNight()
        val civ = vm.s.alivePlayers.filter { it.role == Role.CIVILIAN }
        val nominator = vm.s.alivePlayers.first { it.id != civ[0].id }
        val nominator2 = vm.s.alivePlayers.first { it.id != civ[1].id && it.id != nominator.id }
        vm.nominate(nominator.id, civ[0].id)
        vm.nominate(nominator2.id, civ[1].id)
        vm.finishDaySpeeches()
        vm.setVote(civ[0].id, 6); vm.setVote(civ[1].id, 4); vm.submitVote()
        vm.finishLastSpeech()

        assertEquals(Phase.NIGHT, vm.s.phase)
        vm.setMafiaAir(true)
        assertTrue(vm.s.night.mafiaAir)
        assertNull(vm.s.night.mafiaTarget)
        assertFalse(vm.s.night.mafiaMissed)

        vm.setDonSpecial(skipped = true)
        vm.setSheriffSpecial(air = true)
        repeat(vm.s.nightSteps.size) { vm.nightNext() }

        assertEquals(Phase.MORNING, vm.s.phase)
        assertNull(vm.s.lastNight.killedId)
        assertTrue(vm.s.log.any { it.key == "log_mafia_air" })
        assertTrue(vm.s.log.any { it.key == "log_don_skipped" })
        assertTrue(vm.s.log.any { it.key == "log_sheriff_air" })
    }

    @Test
    fun `таймери окремо зберігають день 1 та інші дні через MafiaStore`() {
        val memStore = object : com.serg.mafia.data.MafiaStore {
            var r: List<String> = emptyList()
            var h: List<com.serg.mafia.model.GameRecord> = emptyList()
            var t: com.serg.mafia.model.TimerConfig = com.serg.mafia.model.TimerConfig()
            override fun loadRoster(): List<String> = r
            override fun saveRoster(names: List<String>) { r = names }
            override fun loadHistory(): List<com.serg.mafia.model.GameRecord> = h
            override fun saveHistory(records: List<com.serg.mafia.model.GameRecord>) { h = records }
            override fun loadTimers(): com.serg.mafia.model.TimerConfig = t
            override fun saveTimers(config: com.serg.mafia.model.TimerConfig) { t = config }
        }
        val vm = GameViewModel(store = memStore)
        vm.updateTimers(vm.s.setup.timers.copy(day1SpeechSeconds = 45, daySpeechSeconds = 60, freeSeatingSeconds = 20))
        assertEquals(45, memStore.t.day1SpeechSeconds)
        assertEquals(60, memStore.t.daySpeechSeconds)
        assertEquals(20, memStore.t.freeSeatingSeconds)
        vm.resetTimers()
        assertEquals(60, memStore.t.day1SpeechSeconds)
        assertEquals(30, memStore.t.freeSeatingSeconds)
    }

    @Test
    fun `некласичні налаштування тримають Дона=1, мафію до половини і мирних останніми`() {
        val vm = GameViewModel()
        vm.updateSetup {
            it.copy(
                nonClassic = true,
                totalPlayers = 12,
                mafiaCount = 99, // має обрізатись до 6 (половина від 12)
                hasSheriff = true,
                hasDoctor = true,
                hasAvenger = true,
                hasButterflyRed = true,
                hasButterflyBlack = true,
                hasButterflyMafia = true,
            )
        }
        val st = vm.s.setup
        assertEquals(12, st.playerCount)
        assertEquals(1, st.roleCounts[Role.DON])
        assertEquals(5, st.activeMafiaCount) // 12 - (1+1+1+1+1+1+1) = 5 максимум при 7 спецролях
        assertEquals(Role.CIVILIAN, st.roleCounts.keys.last())
        assertEquals(0, st.civilianCount)

        // Додавання 2 мирних збільшує стіл до 14
        vm.updateSetup { it.copy(totalPlayers = it.fixedNonCivCount + 2) }
        assertEquals(14, vm.s.setup.playerCount)
        assertEquals(2, vm.s.setup.civilianCount)
    }

    @Test
    fun `симетричне блокування метеликів не залежить від порядку прокидання`() {
        val players = listOf(
            com.serg.mafia.model.Player(0, "Ч.мет", Role.BUTTERFLY_RED),
            com.serg.mafia.model.Player(1, "Чр.мет", Role.BUTTERFLY_BLACK),
            com.serg.mafia.model.Player(2, "Шериф", Role.SHERIFF),
            com.serg.mafia.model.Player(3, "Дон", Role.DON),
        )
        // Кейс 1: Ч.мет -> Чр.мет, Чр.мет -> Шериф ⇒ Чр.мет заблокована, Шериф НЕ заблокований!
        val g1 = com.serg.mafia.model.GameState(
            setup = com.serg.mafia.model.Setup(nonClassic = true),
            players = players,
            night = com.serg.mafia.model.NightActions(
                butterflyRedTarget = 1,
                butterflyBlackTarget = 2,
            ),
        )
        val (blockedBf1, eff1) = g1.computeButterflyBlocks()
        assertEquals(setOf(1), blockedBf1)
        assertEquals(setOf(1), eff1)
        assertFalse(g1.isStepBlocked(NightStepRole.SHERIFF_CHECK))

        // Кейс 2: взаємний блок Ч.мет -> Чр.мет і Чр.мет -> Ч.мет ⇒ обидві не спрацьовують!
        val g2 = g1.copy(
            night = com.serg.mafia.model.NightActions(
                butterflyRedTarget = 1,
                butterflyBlackTarget = 0,
            ),
        )
        val (blockedBf2, eff2) = g2.computeButterflyBlocks()
        assertEquals(setOf(0, 1), blockedBf2)
        assertTrue(eff2.isEmpty())
    }

    @Test
    fun `лікар рятує, месник вбиває, а метелик-мафіозі стає мафією коли всі мафії вибули`() {
        val vm = GameViewModel()
        vm.updateSetup {
            it.copy(
                nonClassic = true,
                totalPlayers = 8,
                mafiaCount = 0, // лише 1 Дон
                hasSheriff = true,
                hasDoctor = true,
                hasAvenger = true,
                hasButterflyRed = false,
                hasButterflyBlack = true,
                hasButterflyMafia = true,
            )
        }
        vm.startDeal()
        vm.finishDeal()
        vm.finishFirstNight()

        // Знаходимо Дона і голосуємо його в 1-й день → метелик-мафіозі має стати мафією, чорні НЕ програють!
        val don = vm.s.players.first { it.role == Role.DON }
        val bfMafia = vm.s.players.first { it.role == Role.BUTTERFLY_MAFIA }
        val otherCiv = vm.s.alivePlayers.first { it.id != don.id && it.role == Role.CIVILIAN }
        val voter1 = vm.s.alivePlayers.first { it.id != don.id && it.id != otherCiv.id }
        val voter2 = vm.s.alivePlayers.first { it.id != don.id && it.id != voter1.id && it.id != otherCiv.id }
        vm.nominate(voter1.id, don.id)
        vm.nominate(voter2.id, otherCiv.id)
        vm.finishDaySpeeches()
        vm.setVote(don.id, vm.s.alivePlayers.size - 1)
        vm.setVote(otherCiv.id, 1)
        vm.submitVote()

        assertTrue(vm.s.player(bfMafia.id).promotedToMafia)
        assertTrue(vm.s.player(bfMafia.id).isActingMafia)
        assertFalse(vm.s.player(bfMafia.id).isActingButterfly)
        assertNull(vm.s.winner) // чорні ще живі через промоушн!
        vm.finishLastSpeech()

        // Вночі промотована метелик-мафіозі стріляє в target1, Месник у target2, Лікар лікує target1 → помирає ЛИШЕ target2!
        assertEquals(Phase.NIGHT, vm.s.phase)
        val targets = vm.s.alivePlayers.filter { it.role == Role.CIVILIAN }
        val savedTarget = targets[0]
        val avengerTarget = targets[1]
        vm.chooseNightTarget(NightStepRole.MAFIA_SHOOT, savedTarget.id)
        vm.chooseNightTarget(NightStepRole.DOCTOR_HEAL, savedTarget.id)
        vm.chooseNightTarget(NightStepRole.AVENGER_KILL, avengerTarget.id)
        vm.setNightSpecial(NightStepRole.BUTTERFLY_BLACK, skipped = true)
        vm.setNightSpecial(NightStepRole.SHERIFF_CHECK, skipped = true)
        repeat(vm.s.nightSteps.size) { vm.nightNext() }

        assertEquals(Phase.MORNING, vm.s.phase)
        assertEquals(listOf(avengerTarget.id), vm.s.lastNight.killedIds)
        assertTrue(vm.s.player(savedTarget.id).alive)
        assertFalse(vm.s.player(avengerTarget.id).alive)
    }

    @Test
    fun `некласичні ігри не нараховують бали ФІІМ але йдуть у загальну статистику`() {
        val classic = com.serg.mafia.model.GameRecord(
            id = "c1",
            timestampMs = 1L,
            winner = Faction.RED,
            isDraw = false,
            ppkReason = false,
            isNonClassic = false,
            players = listOf(com.serg.mafia.model.GamePlayerRecord(1, "Олег", Role.CIVILIAN, true, 0)),
            log = emptyList(),
        )
        val nonClassic = com.serg.mafia.model.GameRecord(
            id = "nc1",
            timestampMs = 2L,
            winner = Faction.RED,
            isDraw = false,
            ppkReason = false,
            isNonClassic = true,
            players = listOf(com.serg.mafia.model.GamePlayerRecord(1, "Олег", Role.AVENGER, true, 0)),
            log = emptyList(),
        )
        val standings = com.serg.mafia.model.computeStandings(listOf(classic, nonClassic))
        assertEquals(1, standings.size)
        assertEquals(1, standings[0].games) // тільки класична!
        assertEquals(1.3, standings[0].totalPoints, 1e-9)

        val stats = com.serg.mafia.model.computeOverallStats(listOf(classic, nonClassic))
        assertEquals(1, stats.size)
        assertEquals(2, stats[0].games) // обидві!
        assertEquals(1, stats[0].classicGames)
        assertEquals(1, stats[0].nonClassicGames)
        assertEquals(100, stats[0].winRatePercent)
    }

    @Test
    fun `у ніч знайомства некласики прокидаються всі активні ролі, а метелики окремо від мафії`() {
        val vm = GameViewModel()
        vm.updateSetup {
            it.copy(
                nonClassic = true,
                totalPlayers = 10,
                mafiaCount = 1,
                hasSheriff = true,
                hasDoctor = true,
                hasAvenger = true,
                hasButterflyRed = true,
                hasButterflyBlack = true,
                hasButterflyMafia = true,
            )
        }
        vm.startDeal()
        vm.finishDeal()
        assertEquals(
            listOf(
                com.serg.mafia.model.FirstNightStep.BUTTERFLY_RED_MARK,
                com.serg.mafia.model.FirstNightStep.BUTTERFLY_BLACK_MARK,
                com.serg.mafia.model.FirstNightStep.BUTTERFLY_MAFIA_MARK,
                com.serg.mafia.model.FirstNightStep.MAFIA_INTRO,
                com.serg.mafia.model.FirstNightStep.DON_MARK,
                com.serg.mafia.model.FirstNightStep.SHERIFF_MARK,
                com.serg.mafia.model.FirstNightStep.DOCTOR_MARK,
                com.serg.mafia.model.FirstNightStep.AVENGER_MARK,
                com.serg.mafia.model.FirstNightStep.FREE_SEATING,
            ),
            vm.s.firstNightSteps,
        )
        // Чорний метелик і непромотований метелик-мафіозі НЕ належать до діючої мафії!
        assertEquals(2, vm.s.players.count { it.isActingMafia }) // лише Дон + 1 Мафія
    }

    @Test
    fun `випадковий перший мовець 1-го дня реально говорить першим і зсувається на наступний день`() {
        val vm = GameViewModel()
        vm.updateSetup {
            it.copy(
                nonClassic = true,
                totalPlayers = 8,
                mafiaCount = 1,
                dayStartOrder = com.serg.mafia.model.DayStartOrder.RANDOM_FIRST_THEN_SHIFT,
            )
        }
        vm.startDeal()
        vm.finishDeal()
        vm.finishFirstNight()
        val day1First = vm.s.lastDayFirstSpeakerId!!
        assertEquals(day1First, vm.s.speakerId)
        assertEquals(day1First, vm.s.speechQueue().first().id)
        vm.finishDaySpeeches()
        vm.setMafiaMiss(true)
        repeat(vm.s.nightSteps.size) { vm.nightNext() }
        vm.startDay()
        val expectedDay2 = (day1First + 1) % vm.s.players.size
        assertEquals(expectedDay2, vm.s.lastDayFirstSpeakerId)
        assertEquals(expectedDay2, vm.s.speakerId)
    }

    @Test
    fun `некласика з №1 + зсув іде 1, 2, 5 при вибулих 2, 3, 4`() {
        val vm = GameViewModel()
        vm.updateSetup {
            it.copy(
                nonClassic = true,
                totalPlayers = 14,
                mafiaCount = 3,
                hasDoctor = false,
                hasAvenger = false,
                dayStartOrder = com.serg.mafia.model.DayStartOrder.CLASSIC_SHIFT,
            )
        }
        vm.startDeal()
        vm.finishDeal()
        vm.finishFirstNight()
        assertEquals(0, vm.s.lastDayFirstSpeakerId)
        assertEquals(0, vm.s.speakerId)

        // Перехід на День 2 без смертей → має почати №2 (id = 1)
        vm.finishDaySpeeches()
        vm.setMafiaMiss(true)
        repeat(vm.s.nightSteps.size) { vm.nightNext() }
        vm.startDay()
        assertEquals(1, vm.s.lastDayFirstSpeakerId)
        assertEquals(1, vm.s.speakerId)

        // Вибиваємо №2, №3, №4 (id = 1, 2, 3) і переходимо на День 3 → має почати №5 (id = 4)
        repeat(4) { vm.addFoul(1) }
        repeat(4) { vm.addFoul(2) }
        repeat(4) { vm.addFoul(3) }
        vm.finishDaySpeeches()
        vm.setMafiaMiss(true)
        repeat(vm.s.nightSteps.size) { vm.nightNext() }
        vm.startDay()
        assertEquals(4, vm.s.lastDayFirstSpeakerId)
        assertEquals(4, vm.s.speakerId)
    }

    @Test
    fun `лічильник ночей без вибувань скидається при голосуванні та фолах`() {
        val vm = game()
        vm.finishDeal(); vm.finishFirstNight(); vm.finishDaySpeeches()

        // Ніч 2: промах → 1
        vm.setMafiaMiss(true); repeat(vm.s.nightSteps.size) { vm.nightNext() }
        assertEquals(1, vm.s.idleNightCount)
        vm.startDay()

        // Голосування на 2-му дні вибиває мирного → скидає до 0!
        val civ = vm.s.alivePlayers.first { it.role == Role.CIVILIAN }
        val voter = vm.s.alivePlayers.first { it.id != civ.id }
        vm.nominate(voter.id, civ.id)
        vm.finishDaySpeeches()
        vm.setVote(civ.id, vm.s.alivePlayers.size)
        vm.submitVote()
        assertEquals(0, vm.s.idleNightCount)
        vm.finishLastSpeech()

        // Ніч 3: промах → знову 1 (не 2)
        vm.setMafiaMiss(true); repeat(vm.s.nightSteps.size) { vm.nightNext() }
        assertEquals(1, vm.s.idleNightCount)
        vm.startDay()

        // Вилучення 4-м фолом → скидає до 0!
        val victim = vm.s.alivePlayers.first { it.role == Role.CIVILIAN }
        repeat(4) { vm.addFoul(victim.id) }
        assertEquals(0, vm.s.idleNightCount)
    }

    @Test
    fun `у некласиці можна вимкнути перевірку дона на шерифа`() {
        val vm = GameViewModel()
        vm.updateSetup {
            it.copy(
                nonClassic = true,
                totalPlayers = 8,
                mafiaCount = 1,
                hasSheriff = true,
                hasDonCheck = false,
            )
        }
        vm.startDeal()
        vm.finishDeal()
        assertFalse(vm.s.firstNightSteps.contains(com.serg.mafia.model.FirstNightStep.DON_MARK))
        assertFalse(vm.s.nightSteps.contains(NightStepRole.DON_CHECK))
        assertTrue(vm.s.nightSteps.contains(NightStepRole.SHERIFF_CHECK))

        // У класичному режимі перевірка дона завжди активна
        val classic = game()
        classic.finishDeal()
        assertTrue(classic.s.nightSteps.contains(NightStepRole.DON_CHECK))
    }

    @Test
    fun `перейменування гравця з пробілами оновлює історію партій і обʼєднує рейтинг`() {
        var savedRoster: List<String> = emptyList()
        var savedHistory: List<com.serg.mafia.model.GameRecord> = emptyList()
        val store = object : com.serg.mafia.data.MafiaStore {
            override fun loadRoster() = savedRoster
            override fun saveRoster(names: List<String>) { savedRoster = names }
            override fun loadHistory() = savedHistory
            override fun saveHistory(records: List<com.serg.mafia.model.GameRecord>) { savedHistory = records }
        }
        val vm = GameViewModel(store = store)
        vm.selectPlayerForSeat(0, "  Олег   Іванов  ")
        assertEquals(listOf("Олег Іванов"), vm.roster)
        assertEquals("Олег Іванов", vm.s.setup.names[0])

        val record = com.serg.mafia.model.GameRecord(
            id = "g1",
            timestampMs = 1L,
            winner = Faction.RED,
            isDraw = false,
            ppkReason = false,
            bestMovePlayerName = "Олег Іванов",
            bestMovePlayerRole = Role.CIVILIAN,
            bestMoveBlackHits = 2,
            players = listOf(
                com.serg.mafia.model.GamePlayerRecord(
                    seat = 1,
                    name = "Олег Іванов",
                    role = Role.CIVILIAN,
                    aliveAtEnd = false,
                    fouls = 0,
                ),
            ),
            log = listOf(com.serg.mafia.model.LogEntry("log_best_move", listOf("Олег Іванов", "2, 3"))),
        )
        vm.updateGameRecord(record)

        vm.renameRosterPlayer("Олег Іванов", "  Олег  Петренко ")
        assertEquals(listOf("Олег Петренко"), vm.roster)
        assertEquals(listOf("Олег Петренко"), savedRoster)
        assertEquals("Олег Петренко", vm.s.setup.names[0])
        assertEquals("Олег Петренко", vm.history.single().players.single().name)
        assertEquals("Олег Петренко", vm.history.single().bestMovePlayerName)
        assertEquals("Олег Петренко", vm.history.single().log.single().args[0])
        assertEquals("Олег Петренко", savedHistory.single().players.single().name)

        // Рейтинг зберігає одну стрічку й не губить бонус найкращого ходу (+0.5)
        val standing = vm.standings.single()
        assertEquals("Олег Петренко", standing.name)
        assertEquals(0.5, standing.bestMovePoints, 0.001)
    }

    @Test
    fun `найкращий хід за 2 чорних не губиться після 3-ї ночі та відкату`() {
        val vm = game()
        vm.finishDeal()
        vm.finishFirstNight()
        vm.finishDaySpeeches()

        // Ніч 2: мафія вбиває червоного
        val victim = vm.s.players.first { it.role == Role.CIVILIAN }
        val blacks = vm.s.players.filter { it.role.isBlack }.take(2)
        val otherRed = vm.s.players.first { it.role == Role.CIVILIAN && it.id != victim.id }
        vm.chooseNightTarget(NightStepRole.MAFIA_SHOOT, victim.id)
        repeat(vm.s.nightSteps.size) { vm.nightNext() }
        assertEquals(Phase.BEST_MOVE, vm.s.phase)

        // Гравець називає 2 чорних і 1 червоного
        vm.toggleBestMovePick(blacks[0].id)
        vm.toggleBestMovePick(blacks[1].id)
        vm.toggleBestMovePick(otherRed.id)
        vm.finishBestMove()
        assertEquals(2, vm.s.bestMoveBlackHits)
        assertEquals(0.5, vm.s.bestMoveBonus, 1e-6)

        // Проходимо Ранок 2 → Останнє слово → День 2 → Ніч 3
        vm.startDay()
        vm.finishLastSpeech()
        vm.finishDaySpeeches()
        assertEquals(3, vm.s.nightNumber)
        assertEquals(victim.id, vm.s.bestMovePlayerId)
        assertEquals(3, vm.s.bestMovePicks.size)

        // Перевіряємо, що відкат з Ранку 3 назад у Ніч 3 теж НЕ стирає Найкращий хід
        vm.setMafiaMiss(true)
        repeat(vm.s.nightSteps.size) { vm.nightNext() }
        assertEquals(Phase.MORNING, vm.s.phase)
        vm.morningBack()
        assertEquals(victim.id, vm.s.bestMovePlayerId)
        assertEquals(3, vm.s.bestMovePicks.size)

        // Завершуємо партію перемогою чорних (ППК червоних)
        vm.awardOppositeTeamVictory(Faction.RED)
        val rec = vm.history.single()
        val victimRec = rec.players.first { it.seat == victim.id + 1 }
        assertEquals(victim.name, rec.bestMovePlayerName)
        assertEquals(2, rec.bestMoveBlackHits)
        assertEquals(0.5, rec.bestMoveBonus(victimRec), 1e-6)
        assertEquals(0.8, rec.gameTotalWithoutComp(victimRec), 1e-6) // 0.3 поразка + 0.5 НХ

        val st = vm.standings.first { it.name == victim.name }
        assertEquals(0.5, st.bestMovePoints, 1e-6)
        assertEquals(0.8, st.totalPoints, 1e-6)
    }
}
