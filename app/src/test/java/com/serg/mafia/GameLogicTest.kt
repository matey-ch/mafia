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
        // Виставляємо останнього чорного на голосування на день 2 (після пропущених голосувань)
        var guard = 0
        while (vm.s.phase != Phase.VOTE && guard++ < 10) {
            if (vm.s.phase == Phase.DAY) {
                val speaker = vm.s.speakerId!!
                if (speaker != blacks[2].id && vm.s.nominationOf(speaker) == null) {
                    vm.nominate(speaker, blacks[2].id)
                }
                vm.finishDaySpeeches()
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
}
