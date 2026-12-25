package com.serg.mafia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serg.mafia.audio.Sfx
import com.serg.mafia.model.FiimRules
import com.serg.mafia.model.GameViewModel
import com.serg.mafia.model.NightStepRole
import com.serg.mafia.model.Role

private val DeadBoxBg = Color(0xFF2D2B32)
private val DeadBoxBorder = Color(0xFF5A5563)
private val DeadBoxText = Color(0xFFB5B0BF)

/**
 * Друга і наступні ночі за ФІІМ (§4.5):
 * 1) Стрільба мафії (жертва або промах) → 2) Дон (10 с) → 3) Шериф (10 с).
 */
@Composable
fun NightScreen(vm: GameViewModel) {
    val s = vm.s
    val music = LocalMusic.current
    val steps = s.nightSteps
    val step = steps.getOrNull(s.nightStepIndex) ?: return

    val selected = when (step) {
        NightStepRole.MAFIA_SHOOT -> s.night.mafiaTarget
        NightStepRole.DON_CHECK -> s.night.donCheck
        NightStepRole.SHERIFF_CHECK -> s.night.sheriffCheck
    }

    val actorDead = when (step) {
        NightStepRole.MAFIA_SHOOT -> s.aliveBlack.isEmpty()
        NightStepRole.DON_CHECK -> s.aliveHolders(Role.DON).isEmpty()
        NightStepRole.SHERIFF_CHECK -> s.aliveHolders(Role.SHERIFF).isEmpty()
    }

    val portraitRole = when (step) {
        NightStepRole.MAFIA_SHOOT -> Role.MAFIA
        NightStepRole.DON_CHECK -> Role.DON
        NightStepRole.SHERIFF_CHECK -> Role.SHERIFF
    }

    val nextLabel = when {
        actorDead -> if (s.nightStepIndex == steps.lastIndex) t("night_finish") else t("next")
        step == NightStepRole.MAFIA_SHOOT && selected != null -> t("night_shoot_next", selected + 1)
        step == NightStepRole.MAFIA_SHOOT -> t("night_miss_next")
        s.nightStepIndex == steps.lastIndex && selected != null -> t("night_finish_with", selected + 1)
        s.nightStepIndex == steps.lastIndex -> t("night_finish_skip")
        selected != null -> t("night_check_next", selected + 1)
        else -> t("night_skip_check")
    }

    Screen(
        title = t("night_title", s.nightNumber),
        subtitle = t("night_step", s.nightStepIndex + 1, steps.size),
        bottom = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(t("back"), Modifier.weight(1f)) { vm.nightBack() }
                BigButton(
                    nextLabel,
                    Modifier.weight(2f),
                    color = if (step == NightStepRole.MAFIA_SHOOT && !actorDead && selected == null) Surface2 else Blood,
                ) { vm.nightNext() }
            }
        },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            StepIndicatorBar(
                labels = listOf(t("step_label_shoot"), t("step_label_don"), t("step_label_sheriff")),
                activeIndex = s.nightStepIndex,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RolePortraitCard(portraitRole, size = 64, showTitle = false)
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(t(step.titleKey), style = MaterialTheme.typography.titleLarge, color = Gold)
                    Text(t(step.promptKey), color = Muted, fontSize = 12.sp)
                    if (step == NightStepRole.MAFIA_SHOOT && s.aliveBlack.size > 1) {
                        Text(t("blacks_alive", s.aliveBlack.size), color = BlackTeam, fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))

            SpeechTimer(
                totalSeconds = step.timerSeconds,
                key = "night-${s.nightNumber}-${step.name}",
                autoStart = false,
                compact = true,
                onFinished = { music.sfx(Sfx.TIMEUP) },
            )
            Spacer(Modifier.height(8.dp))

            if (actorDead) {
                DeadRolePlaceholder(Modifier.fillMaxWidth().height(260.dp))
            } else {
                if (step == NightStepRole.MAFIA_SHOOT) {
                    val missActive = s.night.mafiaMissed
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (missActive) Moon.copy(alpha = 0.22f) else Surface1)
                            .border(
                                1.5.dp,
                                if (missActive) Moon else CardBorder,
                                RoundedCornerShape(12.dp),
                            )
                            .clickable { vm.setMafiaMiss(!missActive) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (missActive) Icons.Filled.Check else Icons.Filled.GpsOff,
                            contentDescription = null,
                            tint = if (missActive) Moon else Muted,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (missActive) t("miss_banner_fiim") else t("mark_miss"),
                            color = if (missActive) Moon else Color(0xFFEDE7F2),
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (step == NightStepRole.DON_CHECK && selected != null) {
                    val target = s.player(selected)
                    Banner(
                        if (target.role == Role.SHERIFF) t("is_sheriff") else t("not_sheriff"),
                        if (target.role == Role.SHERIFF) Gold else Muted,
                    )
                    Spacer(Modifier.height(8.dp))
                }

                if (step == NightStepRole.SHERIFF_CHECK && selected != null) {
                    val target = s.player(selected)
                    Banner(
                        t("check_result", target.name, t(factionKey(target.role.checksAs))),
                        factionColor(target.role.checksAs),
                    )
                    Spacer(Modifier.height(8.dp))
                }

                SeatPickerGrid(
                    players = s.players,
                    isSelected = { it.id == selected },
                    isEnabled = { it.alive },
                    accentColor = when (step) {
                        NightStepRole.MAFIA_SHOOT -> ErrorRed
                        NightStepRole.DON_CHECK -> Gold
                        NightStepRole.SHERIFF_CHECK -> Gold
                    },
                    badgeFor = { p ->
                        when {
                            !p.alive -> t("seat_dead") to Muted
                            step == NightStepRole.SHERIFF_CHECK ->
                                t(factionKey(p.role.checksAs)) to factionColor(p.role.checksAs)
                            step == NightStepRole.DON_CHECK && p.role == Role.SHERIFF ->
                                t("badge_sheriff") to Gold
                            step == NightStepRole.MAFIA_SHOOT && p.role.isBlack ->
                                t("badge_own") to BlackTeam
                            else -> null
                        }
                    },
                    onSelect = { id ->
                        vm.chooseNightTarget(step, if (selected == id) null else id)
                    },
                )
            }
        }
    }
}

/** Найкращий хід (§4.5.9, §8.2): перший убитий у 2-гу ніч називає до 3 чорних номерів за 20 с. */
@Composable
fun BestMoveScreen(vm: GameViewModel) {
    val s = vm.s
    val music = LocalMusic.current
    val victim = s.bestMovePlayerId?.let { s.playerOrNull(it) } ?: return

    Screen(
        title = t("best_move_title"),
        subtitle = t("best_move_sub", victim.id + 1, victim.name),
        bottom = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(t("back"), Modifier.weight(1f)) { vm.bestMoveBack() }
                BigButton(t("best_move_accept"), Modifier.weight(2f)) { vm.finishBestMove() }
            }
        },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                // FIX: передаємо всі 3 аргументи (раніше було 2 → MissingFormatArgumentException!)
                t("best_move_prompt", FiimRules.BEST_MOVE_MAX_PICKS, s.bestMovePicks.size, FiimRules.BEST_MOVE_MAX_PICKS),
                color = Muted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            SpeechTimer(
                totalSeconds = FiimRules.BEST_MOVE_SECONDS,
                key = "best-move-${victim.id}",
                autoStart = false,
                compact = true,
                onFinished = { music.sfx(Sfx.TIMEUP) },
            )
            Spacer(Modifier.height(10.dp))
            if (s.bestMovePicks.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    s.bestMovePicks.sorted().forEach { id ->
                        Text(
                            "№${id + 1} ×",
                            color = Ink,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Gold)
                                .clickable { vm.toggleBestMovePick(id) }
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            SeatPickerGrid(
                players = s.players,
                isSelected = { it.id in s.bestMovePicks },
                isEnabled = { it.id != victim.id && (it.id in s.bestMovePicks || s.bestMovePicks.size < FiimRules.BEST_MOVE_MAX_PICKS) },
                accentColor = Gold,
                badgeFor = { p ->
                    when {
                        p.id == victim.id -> t("seat_dead") to Muted
                        p.id in s.bestMovePicks -> t("best_move_badge") to Gold
                        else -> null
                    }
                },
                onSelect = { id -> vm.toggleBestMovePick(id) },
            )
        }
    }
}

@Composable
private fun DeadRolePlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(DeadBoxBg)
            .border(1.5.dp, DeadBoxBorder.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Filled.PersonOff,
                contentDescription = null,
                tint = DeadBoxText,
                modifier = Modifier.size(48.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                t("role_dead_night"),
                color = DeadBoxText,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                t("role_dead_night_hint"),
                color = DeadBoxText.copy(alpha = 0.8f),
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun Banner(text: String, color: Color) {
    Text(
        text,
        color = color,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(12.dp),
    )
}
