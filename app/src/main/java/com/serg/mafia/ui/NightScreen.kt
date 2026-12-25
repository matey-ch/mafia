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
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serg.mafia.model.FiimRules
import com.serg.mafia.model.GameViewModel
import com.serg.mafia.model.NightStepRole
import com.serg.mafia.model.Role

private val DeadBoxBg = Color(0xFF2D2B32)
private val DeadBoxBorder = Color(0xFF5A5563)
private val DeadBoxText = Color(0xFFB5B0BF)

/**
 * Друга і наступні ночі:
 * 1) Стрільба мафії → 2) Дон → 3) Шериф → 4) Вільна посадка (автостарт таймера).
 */
@Composable
fun NightScreen(vm: GameViewModel) {
    val s = vm.s
    val steps = s.nightSteps
    val step = steps.getOrNull(s.nightStepIndex) ?: return

    val selected = when (step) {
        NightStepRole.MAFIA_SHOOT -> s.night.mafiaTarget
        NightStepRole.DON_CHECK -> s.night.donCheck
        NightStepRole.SHERIFF_CHECK -> s.night.sheriffCheck
        NightStepRole.FREE_SEATING -> null
    }

    val actorDead = when (step) {
        NightStepRole.MAFIA_SHOOT -> s.aliveBlack.isEmpty()
        NightStepRole.DON_CHECK -> s.aliveHolders(Role.DON).isEmpty()
        NightStepRole.SHERIFF_CHECK -> s.aliveHolders(Role.SHERIFF).isEmpty()
        NightStepRole.FREE_SEATING -> false
    }

    val hasChoice = when (step) {
        NightStepRole.MAFIA_SHOOT -> actorDead || selected != null || s.night.mafiaMissed || s.night.mafiaAir
        NightStepRole.DON_CHECK -> actorDead || selected != null || s.night.donSkipped || s.night.donAir
        NightStepRole.SHERIFF_CHECK -> actorDead || selected != null || s.night.sheriffSkipped || s.night.sheriffAir
        NightStepRole.FREE_SEATING -> true
    }

    val portraitRole = when (step) {
        NightStepRole.MAFIA_SHOOT -> Role.MAFIA
        NightStepRole.DON_CHECK -> Role.DON
        NightStepRole.SHERIFF_CHECK -> Role.SHERIFF
        NightStepRole.FREE_SEATING -> null
    }

    val nextLabel = when {
        step == NightStepRole.FREE_SEATING -> t("night_to_morning")
        actorDead -> t("next")
        !hasChoice -> t("night_choose_first")
        step == NightStepRole.MAFIA_SHOOT && s.night.mafiaMissed -> t("night_miss_next")
        step == NightStepRole.MAFIA_SHOOT && s.night.mafiaAir -> t("night_air_next")
        step == NightStepRole.MAFIA_SHOOT && selected != null -> t("night_shoot_next", selected + 1)
        step == NightStepRole.DON_CHECK && s.night.donSkipped -> t("night_overslept_next")
        step == NightStepRole.DON_CHECK && s.night.donAir -> t("night_air_next")
        step == NightStepRole.SHERIFF_CHECK && s.night.sheriffSkipped -> t("night_overslept_next")
        step == NightStepRole.SHERIFF_CHECK && s.night.sheriffAir -> t("night_air_next")
        selected != null -> t("night_check_next", selected + 1)
        else -> t("next")
    }

    val timerSec = s.setup.timers.forNight(step)

    Screen(
        title = t("night_title", s.nightNumber),
        subtitle = t("night_step", s.nightStepIndex + 1, steps.size),
        bottom = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(t("back"), Modifier.weight(1f)) { vm.nightBack() }
                BigButton(
                    nextLabel,
                    Modifier.weight(2f),
                    enabled = hasChoice,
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
                labels = listOf(
                    t("step_label_shoot"),
                    t("step_label_don"),
                    t("step_label_sheriff"),
                    t("step_label_seating"),
                ),
                activeIndex = s.nightStepIndex,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (portraitRole != null) {
                    RolePortraitCard(portraitRole, size = 64, showTitle = false)
                } else {
                    Box(
                        Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Surface2)
                            .border(1.5.dp, Gold.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.SelfImprovement,
                            contentDescription = null,
                            tint = Gold,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }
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
                totalSeconds = timerSec,
                key = "night-${s.nightNumber}-${step.name}-$timerSec",
                autoStart = step == NightStepRole.FREE_SEATING,
                compact = true,
            )
            Spacer(Modifier.height(8.dp))

            if (step == NightStepRole.FREE_SEATING) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Surface1)
                        .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
                        .padding(vertical = 28.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        t("free_seating_q"),
                        color = Moon,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            } else if (actorDead) {
                DeadRolePlaceholder(Modifier.fillMaxWidth().height(260.dp))
            } else {
                // Спеціальні дії ролі (Промах / У повітря / Проспав)
                when (step) {
                    NightStepRole.MAFIA_SHOOT -> {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NightActionChip(
                                icon = Icons.Filled.GpsOff,
                                label = t("mark_miss_short"),
                                active = s.night.mafiaMissed,
                                modifier = Modifier.weight(1f),
                            ) { vm.setMafiaMiss(!s.night.mafiaMissed) }
                            NightActionChip(
                                icon = Icons.Filled.Air,
                                label = t("mark_air"),
                                active = s.night.mafiaAir,
                                modifier = Modifier.weight(1f),
                            ) { vm.setMafiaAir(!s.night.mafiaAir) }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    NightStepRole.DON_CHECK -> {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NightActionChip(
                                icon = Icons.Filled.Bedtime,
                                label = t("mark_overslept"),
                                active = s.night.donSkipped,
                                modifier = Modifier.weight(1f),
                            ) { vm.setDonSpecial(skipped = !s.night.donSkipped, air = false) }
                            NightActionChip(
                                icon = Icons.Filled.Air,
                                label = t("mark_air"),
                                active = s.night.donAir,
                                modifier = Modifier.weight(1f),
                            ) { vm.setDonSpecial(skipped = false, air = !s.night.donAir) }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    NightStepRole.SHERIFF_CHECK -> {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NightActionChip(
                                icon = Icons.Filled.Bedtime,
                                label = t("mark_overslept"),
                                active = s.night.sheriffSkipped,
                                modifier = Modifier.weight(1f),
                            ) { vm.setSheriffSpecial(skipped = !s.night.sheriffSkipped, air = false) }
                            NightActionChip(
                                icon = Icons.Filled.Air,
                                label = t("mark_air"),
                                active = s.night.sheriffAir,
                                modifier = Modifier.weight(1f),
                            ) { vm.setSheriffSpecial(skipped = false, air = !s.night.sheriffAir) }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    NightStepRole.FREE_SEATING -> Unit
                }

                // Не показуємо ролі всіх підряд:
                // — біля того, хто прокидається, показуємо його роль;
                // — біля вибраного для перевірки показуємо ТІЛЬКИ результат перевірки.
                SeatPickerGrid(
                    players = s.players,
                    isSelected = { it.id == selected },
                    isEnabled = { it.alive },
                    accentColor = when (step) {
                        NightStepRole.MAFIA_SHOOT -> ErrorRed
                        NightStepRole.DON_CHECK, NightStepRole.SHERIFF_CHECK -> Gold
                        NightStepRole.FREE_SEATING -> Gold
                    },
                    badgeFor = { p ->
                        when {
                            !p.alive -> t("seat_dead") to Muted
                            p.id == selected && step == NightStepRole.DON_CHECK -> {
                                if (p.role == Role.SHERIFF) t("check_badge_sheriff") to Gold
                                else t("check_badge_not_sheriff") to Muted
                            }
                            p.id == selected && step == NightStepRole.SHERIFF_CHECK -> {
                                t(factionKey(p.role.checksAs)) to factionColor(p.role.checksAs)
                            }
                            step == NightStepRole.MAFIA_SHOOT && p.role.isBlack ->
                                t(p.role.titleKey) to BlackTeam
                            step == NightStepRole.DON_CHECK && p.role == Role.DON ->
                                t(Role.DON.titleKey) to BlackTeam
                            step == NightStepRole.SHERIFF_CHECK && p.role == Role.SHERIFF ->
                                t(Role.SHERIFF.titleKey) to Gold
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

@Composable
private fun NightActionChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) Moon.copy(alpha = 0.22f) else Surface1)
            .border(1.5.dp, if (active) Moon else CardBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            if (active) Icons.Filled.Check else icon,
            contentDescription = null,
            tint = if (active) Moon else Muted,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            color = if (active) Moon else Color(0xFFEDE7F2),
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            maxLines = 1,
        )
    }
}

/** Найкращий хід (§4.5.9, §8.2): перший убитий у 2-гу ніч називає до 3 чорних номерів. */
@Composable
fun BestMoveScreen(vm: GameViewModel) {
    val s = vm.s
    val victim = s.bestMovePlayerId?.let { s.playerOrNull(it) } ?: return
    val bmSeconds = s.setup.timers.bestMoveSeconds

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
                t("best_move_prompt", FiimRules.BEST_MOVE_MAX_PICKS, s.bestMovePicks.size, FiimRules.BEST_MOVE_MAX_PICKS),
                color = Muted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            SpeechTimer(
                totalSeconds = bmSeconds,
                key = "best-move-${victim.id}-$bmSeconds",
                autoStart = false,
                compact = true,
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
            // Лише виділяємо вибраних кольором без зайвого тексту на плитці
            SeatPickerGrid(
                players = s.players,
                isSelected = { it.id in s.bestMovePicks },
                isEnabled = { it.id != victim.id && (it.id in s.bestMovePicks || s.bestMovePicks.size < FiimRules.BEST_MOVE_MAX_PICKS) },
                accentColor = Gold,
                badgeFor = { p -> if (p.id == victim.id) t("seat_dead") to Muted else null },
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
