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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.PersonOff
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
import com.serg.mafia.audio.Sfx
import com.serg.mafia.model.GameViewModel
import com.serg.mafia.model.Role

private val DeadBoxBg = Color(0xFF2D2B32)
private val DeadBoxBorder = Color(0xFF5A5563)
private val DeadBoxText = Color(0xFFB5B0BF)

private val BlockedBoxBg = Color(0xFF3A1E2B)
private val BlockedBoxBorder = Color(0xFFD47A96)
private val BlockedBoxText = Color(0xFFF3A7BE)

@Composable
fun NightScreen(vm: GameViewModel) {
    val s = vm.s
    val music = LocalMusic.current
    val steps = s.nightSteps
    val step = steps.getOrNull(s.nightStepIndex) ?: return

    val selected = when (step.role) {
        Role.BUTTERFLY -> s.night.butterflyTarget
        Role.MAFIA -> s.night.mafiaTarget
        Role.DON -> s.night.donCheck
        Role.DOCTOR -> s.night.doctorTarget
        Role.SHERIFF -> s.night.sheriffCheck
        Role.MANIAC -> s.night.maniacTarget
        else -> null
    }

    val actorDead = when (step.role) {
        Role.MAFIA -> s.aliveBlack.isEmpty()
        else -> s.aliveHolders(step.role).isEmpty()
    }

    // Носитель роли на этом шаге (для мафии — вся чёрная команда).
    val actorBlocked = !actorDead && when (step.role) {
        Role.MAFIA -> s.aliveBlack.size == 1 && vm.isBlocked(s.aliveBlack.firstOrNull()?.id)
        else -> vm.isBlocked(s.aliveHolders(step.role).firstOrNull()?.id)
    }

    val offerMiss = !actorDead && !actorBlocked && step.role == Role.MAFIA && s.isFirstNight &&
        s.setup.suggestsFirstNightMiss && !s.firstNightMissDecided

    val timerSeconds = if (step.role == Role.MAFIA) s.setup.mafiaNightSeconds else s.setup.roleNightSeconds

    Screen(
        title = t("night_title", s.nightNumber),
        subtitle = t("night_step", s.nightStepIndex + 1, steps.size),
        bottom = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(t("back"), Modifier.weight(1f)) { vm.nightBack() }
                BigButton(
                    if (s.nightStepIndex == steps.lastIndex) t("city_wakes") else t("next"),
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
                RolePortraitCard(step.role, size = 80, showTitle = false)
                Column(Modifier.padding(start = 14.dp).weight(1f)) {
                    Text(t(step.titleKey), style = MaterialTheme.typography.titleLarge, color = Gold)
                    Text(t(step.promptKey), color = Muted, fontSize = 13.sp)
                    if (step.role == Role.MAFIA && s.aliveBlack.size > 1) {
                        Text(
                            t("blacks_alive", s.aliveBlack.size),
                            color = BlackTeam,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            // Ручний таймер для нічної ролі (мафія за дефолтом 1 хв, інші ролі — 10 с).
            SpeechTimer(
                totalSeconds = timerSeconds,
                key = "night-${s.nightNumber}-${s.nightStepIndex}-${step.role}",
                autoStart = false,
                compact = true,
                onFinished = { music.sfx(Sfx.TIMEUP) },
            )
            Spacer(Modifier.height(10.dp))

            when {
                actorDead -> {
                    RoleStatusPlaceholder(
                        bg = DeadBoxBg,
                        border = DeadBoxBorder,
                        tint = DeadBoxText,
                        icon = Icons.Filled.PersonOff,
                        title = t("role_dead_night"),
                        hint = t("role_dead_night_hint"),
                        modifier = Modifier.weight(1f),
                    )
                }
                actorBlocked -> {
                    RoleStatusPlaceholder(
                        bg = BlockedBoxBg,
                        border = BlockedBoxBorder,
                        tint = BlockedBoxText,
                        icon = Icons.Filled.Block,
                        title = t("blocked_banner"),
                        hint = t("blocked_night_hint"),
                        modifier = Modifier.weight(1f),
                    )
                }
                else -> {
                    if (offerMiss) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Surface2)
                                .padding(12.dp),
                        ) {
                            Text(
                                t("miss_offer_head", s.setup.mafiaTotal, s.setup.playerCount),
                                color = Gold,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                            )
                            Text(
                                t("miss_offer_body"),
                                color = Muted,
                                fontSize = 13.sp,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                // Fix 25: use solid Moon instead of Moon@0.7 for sufficient contrast
                                BigButton(t("miss_yes"), Modifier.weight(1f), color = Moon) {
                                    vm.setFirstNightMiss(true)
                                }
                                BigButton(t("miss_no"), Modifier.weight(1f)) {
                                    vm.setFirstNightMiss(false)
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    if (s.night.mafiaMissed && step.role == Role.MAFIA) {
                        Banner(t("miss_banner"), Moon)
                        Spacer(Modifier.height(6.dp))
                    }

                    // Результат проверки комиссара — только ведущему и только тут.
                    if (step.role == Role.SHERIFF && selected != null) {
                        val target = s.player(selected)
                        Banner(
                            t("check_result", target.name, t(factionKey(target.role.checksAs))),
                            factionColor(target.role.checksAs),
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    if (step.role == Role.DON && selected != null) {
                        val target = s.player(selected)
                        Banner(
                            if (target.role == Role.SHERIFF) t("is_sheriff") else t("not_sheriff"),
                            if (target.role == Role.SHERIFF) Gold else Muted,
                        )
                        Spacer(Modifier.height(6.dp))
                    }

                    PlayerPicker(
                        players = s.alivePlayers,
                        selectedId = selected,
                        modifier = Modifier.weight(1f),
                        badgeFor = { p ->
                            when {
                                // Шаг комиссара: ведущий сразу видит принадлежность каждого.
                                step.revealFactions ->
                                    t(factionKey(p.role.checksAs)) to factionColor(p.role.checksAs)
                                step.revealSheriff && p.role == Role.SHERIFF -> t("badge_sheriff") to Gold
                                step.role == Role.MAFIA && p.role.isBlack -> t("badge_own") to BlackTeam
                                step.role == Role.BUTTERFLY && p.id == s.night.butterflyTarget ->
                                    t("badge_block") to Blood
                                else -> null
                            }
                        },
                        onSelect = { id ->
                            vm.chooseNightTarget(step.role, if (selected == id) null else id)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun RoleStatusPlaceholder(
    bg: Color,
    border: Color,
    tint: Color,
    icon: ImageVector,
    title: String,
    hint: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .border(1.5.dp, border.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(48.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                title,
                color = tint,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                hint,
                color = tint.copy(alpha = 0.8f),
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
