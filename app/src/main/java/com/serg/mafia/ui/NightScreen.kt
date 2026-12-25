package com.serg.mafia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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

    Screen(
        title = t("night_title", s.nightNumber),
        subtitle = t("night_step", s.nightStepIndex + 1, steps.size),
        bottom = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(t("back"), Modifier.weight(1f)) { vm.nightBack() }
                BigButton(
                    if (s.nightStepIndex == steps.lastIndex) t("night_finish") else t("next"),
                    Modifier.weight(2f),
                ) { vm.nightNext() }
            }
        },
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RolePortraitCard(portraitRole, size = 80, showTitle = false)
                Column(Modifier.padding(start = 14.dp).weight(1f)) {
                    Text(t(step.titleKey), style = MaterialTheme.typography.titleLarge, color = Gold)
                    Text(t(step.promptKey), color = Muted, fontSize = 13.sp)
                    if (step == NightStepRole.MAFIA_SHOOT && s.aliveBlack.size > 1) {
                        Text(t("blacks_alive", s.aliveBlack.size), color = BlackTeam, fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            SpeechTimer(
                totalSeconds = step.timerSeconds,
                key = "night-${s.nightNumber}-${step.name}",
                autoStart = false,
                compact = true,
                onFinished = { music.sfx(Sfx.TIMEUP) },
            )
            Spacer(Modifier.height(10.dp))

            if (actorDead) {
                DeadRolePlaceholder(Modifier.weight(1f))
            } else {
                if (step == NightStepRole.MAFIA_SHOOT) {
                    GhostButton(
                        if (s.night.mafiaMissed) t("miss_selected") else t("mark_miss"),
                        Modifier.fillMaxWidth(),
                    ) { vm.setMafiaMiss(!s.night.mafiaMissed) }
                    Spacer(Modifier.height(6.dp))
                    if (s.night.mafiaMissed) {
                        Banner(t("miss_banner_fiim"), Moon)
                        Spacer(Modifier.height(6.dp))
                    }
                }

                if (step == NightStepRole.DON_CHECK && selected != null) {
                    val target = s.player(selected)
                    Banner(
                        if (target.role == Role.SHERIFF) t("is_sheriff") else t("not_sheriff"),
                        if (target.role == Role.SHERIFF) Gold else Muted,
                    )
                    Spacer(Modifier.height(6.dp))
                }

                if (step == NightStepRole.SHERIFF_CHECK && selected != null) {
                    val target = s.player(selected)
                    Banner(
                        t("check_result", target.name, t(factionKey(target.role.checksAs))),
                        factionColor(target.role.checksAs),
                    )
                    Spacer(Modifier.height(6.dp))
                }

                PlayerPicker(
                    players = s.alivePlayers,
                    selectedId = selected,
                    modifier = Modifier.weight(1f),
                    badgeFor = { p ->
                        when {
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
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                t("best_move_prompt", s.bestMovePicks.size, FiimRules.BEST_MOVE_MAX_PICKS),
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
                Banner(
                    t("best_move_picked", s.bestMovePicks.sorted().joinToString { "${it + 1}" }),
                    Gold,
                )
                Spacer(Modifier.height(6.dp))
            }
            PlayerPicker(
                players = s.players.filter { it.id != victim.id },
                selectedId = null,
                modifier = Modifier.weight(1f),
                badgeFor = { p ->
                    if (p.id in s.bestMovePicks) t("best_move_badge") to Gold else null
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
