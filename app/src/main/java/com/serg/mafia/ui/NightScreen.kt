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

    val action = s.night.actionFor(step)
    val selected = action.targetId

    val actorPromoted = step == NightStepRole.BUTTERFLY_MAFIA &&
        s.alivePlayers.any { it.role == Role.BUTTERFLY_MAFIA && it.promotedToMafia }

    val actorDead = when (step) {
        NightStepRole.BUTTERFLY_RED -> s.aliveHolders(Role.BUTTERFLY_RED).isEmpty()
        NightStepRole.BUTTERFLY_BLACK -> s.aliveHolders(Role.BUTTERFLY_BLACK).isEmpty()
        NightStepRole.BUTTERFLY_MAFIA -> s.aliveHolders(Role.BUTTERFLY_MAFIA).isEmpty()
        NightStepRole.MAFIA_SHOOT -> s.aliveBlack.isEmpty()
        NightStepRole.DON_CHECK -> s.aliveHolders(Role.DON).isEmpty()
        NightStepRole.SHERIFF_CHECK -> s.aliveHolders(Role.SHERIFF).isEmpty()
        NightStepRole.DOCTOR_HEAL -> s.aliveHolders(Role.DOCTOR).isEmpty()
        NightStepRole.AVENGER_KILL -> s.aliveHolders(Role.AVENGER).isEmpty()
        NightStepRole.FREE_SEATING -> false
    }

    val actorBlocked = !actorDead && !actorPromoted && s.isStepBlocked(step)
    val (_, effectiveBlocked) = s.computeButterflyBlocks()

    val hasChoice = step == NightStepRole.FREE_SEATING || actorDead || actorPromoted || actorBlocked || action.hasChoice

    val portraitRole = when (step) {
        NightStepRole.BUTTERFLY_RED -> Role.BUTTERFLY_RED
        NightStepRole.BUTTERFLY_BLACK -> Role.BUTTERFLY_BLACK
        NightStepRole.BUTTERFLY_MAFIA -> Role.BUTTERFLY_MAFIA
        NightStepRole.MAFIA_SHOOT -> Role.MAFIA
        NightStepRole.DON_CHECK -> Role.DON
        NightStepRole.SHERIFF_CHECK -> Role.SHERIFF
        NightStepRole.DOCTOR_HEAL -> Role.DOCTOR
        NightStepRole.AVENGER_KILL -> Role.AVENGER
        NightStepRole.FREE_SEATING -> null
    }

    val nextLabel = when {
        step == NightStepRole.FREE_SEATING -> t("night_to_morning")
        actorDead || actorPromoted || actorBlocked -> t("next")
        !hasChoice -> t("night_choose_first")
        step == NightStepRole.MAFIA_SHOOT && action.skipped -> t("night_miss_next")
        action.skipped -> t("night_overslept_next")
        action.air -> t("night_air_next")
        step == NightStepRole.MAFIA_SHOOT && selected != null -> t("night_shoot_next", selected + 1)
        (step == NightStepRole.DON_CHECK || step == NightStepRole.SHERIFF_CHECK) && selected != null ->
            t("night_check_next", selected + 1)
        selected != null -> t("night_action_next", selected + 1)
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
                labels = steps.map {
                    when (it) {
                        NightStepRole.BUTTERFLY_RED -> t("step_label_bf_red")
                        NightStepRole.BUTTERFLY_BLACK -> t("step_label_bf_black")
                        NightStepRole.BUTTERFLY_MAFIA -> t("step_label_bf_mafia")
                        NightStepRole.MAFIA_SHOOT -> t("step_label_shoot")
                        NightStepRole.DON_CHECK -> t("step_label_don")
                        NightStepRole.SHERIFF_CHECK -> t("step_label_sheriff")
                        NightStepRole.DOCTOR_HEAL -> t("step_label_doctor")
                        NightStepRole.AVENGER_KILL -> t("step_label_avenger")
                        NightStepRole.FREE_SEATING -> t("step_label_seating")
                    }
                },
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
                soundEnabled = s.setup.timers.nightSoundEnabled,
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
            } else if (actorPromoted) {
                PromotedButterflyPlaceholder(Modifier.fillMaxWidth().height(260.dp))
            } else if (actorDead) {
                DeadRolePlaceholder(Modifier.fillMaxWidth().height(260.dp))
            } else if (actorBlocked) {
                BlockedRolePlaceholder(Modifier.fillMaxWidth().height(260.dp))
            } else {
                // Спеціальні дії ролі (Незістріл/Проспав + У повітря)
                val skipIcon = if (step == NightStepRole.MAFIA_SHOOT) Icons.Filled.GpsOff else Icons.Filled.Bedtime
                val skipLabel = if (step == NightStepRole.MAFIA_SHOOT) t("mark_miss_short") else t("mark_overslept")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NightActionChip(
                        icon = skipIcon,
                        label = skipLabel,
                        active = action.skipped,
                        modifier = Modifier.weight(1f),
                    ) { vm.setNightSpecial(step, skipped = !action.skipped, air = false) }
                    NightActionChip(
                        icon = Icons.Filled.Air,
                        label = t("mark_air"),
                        active = action.air,
                        modifier = Modifier.weight(1f),
                    ) { vm.setNightSpecial(step, skipped = false, air = !action.air) }
                }
                Spacer(Modifier.height(8.dp))

                // Показуємо роль ТІЛЬКИ біля того, хто прокидається,
                // і результат перевірки ТІЛЬКИ біля вибраного гравця.
                // Заблоковані метеликом мафії виділяються рожевим з підписом «роль · заблоковано».
                val blockedPink = Color(0xFFD97C9B)
                val blockedTextPink = Color(0xFFFFB5CC)
                SeatPickerGrid(
                    players = s.players,
                    isSelected = { it.id == selected },
                    isEnabled = { it.alive },
                    tintFor = { p ->
                        if (step == NightStepRole.MAFIA_SHOOT && p.alive && p.isActingMafia && p.id in effectiveBlocked) {
                            blockedPink
                        } else null
                    },
                    accentColor = when (step) {
                        NightStepRole.MAFIA_SHOOT, NightStepRole.AVENGER_KILL -> ErrorRed
                        NightStepRole.DOCTOR_HEAL -> ManiacTeam
                        else -> Gold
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
                            step == NightStepRole.MAFIA_SHOOT && p.isActingMafia -> {
                                val roleLabel = if (p.promotedToMafia) t("badge_promoted_mafia") else t(p.role.titleKey)
                                if (p.id in effectiveBlocked) {
                                    "$roleLabel · ${t("badge_blocked_full")}" to blockedTextPink
                                } else {
                                    roleLabel to BlackTeam
                                }
                            }
                            step == NightStepRole.BUTTERFLY_RED && p.role == Role.BUTTERFLY_RED ->
                                t(Role.BUTTERFLY_RED.titleKey) to RedTeamLight
                            step == NightStepRole.BUTTERFLY_BLACK && p.role == Role.BUTTERFLY_BLACK ->
                                t(Role.BUTTERFLY_BLACK.titleKey) to BlackTeam
                            step == NightStepRole.BUTTERFLY_MAFIA && p.role == Role.BUTTERFLY_MAFIA && !p.promotedToMafia ->
                                t(Role.BUTTERFLY_MAFIA.titleKey) to BlackTeam
                            step == NightStepRole.DON_CHECK && p.role == Role.DON ->
                                t(Role.DON.titleKey) to BlackTeam
                            step == NightStepRole.SHERIFF_CHECK && p.role == Role.SHERIFF ->
                                t(Role.SHERIFF.titleKey) to Gold
                            step == NightStepRole.DOCTOR_HEAL && p.role == Role.DOCTOR ->
                                t(Role.DOCTOR.titleKey) to ManiacTeam
                            step == NightStepRole.AVENGER_KILL && p.role == Role.AVENGER ->
                                t(Role.AVENGER.titleKey) to RedTeamLight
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
private fun PromotedButterflyPlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF281F38))
            .border(1.5.dp, BlackTeam, RoundedCornerShape(18.dp))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                t("butterfly_promoted_night"),
                color = Gold,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                t("butterfly_promoted_night_hint"),
                color = Color(0xFFD6CEE8),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun BlockedRolePlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF3A2230))
            .border(1.5.dp, Color(0xFFD97C9B), RoundedCornerShape(18.dp))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                t("role_blocked_night"),
                color = Color(0xFFFFB5CC),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                t("role_blocked_night_hint"),
                color = Color(0xFFE5B8C8),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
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
                soundEnabled = s.setup.timers.daySoundEnabled,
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
