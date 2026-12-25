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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serg.mafia.audio.Sfx
import com.serg.mafia.model.FirstNightStep
import com.serg.mafia.model.GameViewModel
import com.serg.mafia.model.Role

@Composable
fun IntroNightScreen(vm: GameViewModel) {
    val s = vm.s
    val music = LocalMusic.current
    val steps = s.firstNightSteps
    val step = steps.getOrNull(s.firstNightStepIndex) ?: return

    val actors = when (step) {
        FirstNightStep.BUTTERFLY_RED_MARK -> s.holders(Role.BUTTERFLY_RED)
        FirstNightStep.BUTTERFLY_BLACK_MARK -> s.holders(Role.BUTTERFLY_BLACK)
        FirstNightStep.BUTTERFLY_MAFIA_MARK -> s.holders(Role.BUTTERFLY_MAFIA)
        FirstNightStep.MAFIA_INTRO -> s.players.filter { it.isActingMafia }
        FirstNightStep.DON_MARK -> s.holders(Role.DON)
        FirstNightStep.SHERIFF_MARK -> s.holders(Role.SHERIFF)
        FirstNightStep.DOCTOR_MARK -> s.holders(Role.DOCTOR)
        FirstNightStep.AVENGER_MARK -> s.holders(Role.AVENGER)
        FirstNightStep.FREE_SEATING -> emptyList()
    }

    Screen(
        title = t("night_title", 1),
        subtitle = t("intro_step", s.firstNightStepIndex + 1, steps.size),
        bottom = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (s.firstNightStepIndex > 0) {
                    GhostButton(t("back"), Modifier.weight(1f)) { vm.firstNightBack() }
                }
                BigButton(
                    if (s.firstNightStepIndex == steps.lastIndex) t("city_wakes") else t("next"),
                    Modifier.weight(2f),
                ) { vm.firstNightNext() }
            }
        },
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            StepIndicatorBar(
                labels = steps.map {
                    when (it) {
                        FirstNightStep.BUTTERFLY_RED_MARK -> t("step_label_bf_red")
                        FirstNightStep.BUTTERFLY_BLACK_MARK -> t("step_label_bf_black")
                        FirstNightStep.BUTTERFLY_MAFIA_MARK -> t("step_label_bf_mafia")
                        FirstNightStep.MAFIA_INTRO -> t("step_label_mafia_intro")
                        FirstNightStep.DON_MARK -> t("step_label_don")
                        FirstNightStep.SHERIFF_MARK -> t("step_label_sheriff")
                        FirstNightStep.DOCTOR_MARK -> t("step_label_doctor")
                        FirstNightStep.AVENGER_MARK -> t("step_label_avenger")
                        FirstNightStep.FREE_SEATING -> t("step_label_seating")
                    }
                },
                activeIndex = s.firstNightStepIndex,
            )
            Spacer(Modifier.height(14.dp))
            val portraitRole = when (step) {
                FirstNightStep.BUTTERFLY_RED_MARK -> Role.BUTTERFLY_RED
                FirstNightStep.BUTTERFLY_BLACK_MARK -> Role.BUTTERFLY_BLACK
                FirstNightStep.BUTTERFLY_MAFIA_MARK -> Role.BUTTERFLY_MAFIA
                FirstNightStep.MAFIA_INTRO -> Role.MAFIA
                FirstNightStep.DON_MARK -> Role.DON
                FirstNightStep.SHERIFF_MARK -> Role.SHERIFF
                FirstNightStep.DOCTOR_MARK -> Role.DOCTOR
                FirstNightStep.AVENGER_MARK -> Role.AVENGER
                FirstNightStep.FREE_SEATING -> null
            }
            if (portraitRole != null) {
                RolePortraitCard(portraitRole, size = 96, showTitle = false)
            } else {
                Box(
                    Modifier
                        .size(96.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Surface2)
                        .border(1.5.dp, Gold.copy(alpha = 0.4f), RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.SelfImprovement,
                        contentDescription = null,
                        tint = Gold,
                        modifier = Modifier.size(52.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                t(step.titleKey),
                style = MaterialTheme.typography.titleLarge,
                color = Gold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(t(step.promptKey), color = Muted, textAlign = TextAlign.Center, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))

            SpeechTimer(
                totalSeconds = s.setup.timers.forFirstNight(step),
                key = "first-night-${step.name}-${s.setup.timers.forFirstNight(step)}",
                autoStart = step == FirstNightStep.FREE_SEATING,
                compact = true,
                soundEnabled = s.setup.timers.nightSoundEnabled,
            )
            Spacer(Modifier.height(12.dp))

            if (actors.isNotEmpty()) {
                Text(
                    if (actors.size > 1) t("opens_eyes_many") else t("opens_eyes_one"),
                    color = Moon,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(6.dp))
                LazyColumn(Modifier.weight(1f)) {
                    items(actors, key = { it.id }) { p ->
                        PlayerRow(
                            player = p,
                            badge = t(p.role.titleKey),
                            badgeColor = factionColor(p.role.faction),
                        )
                    }
                }
            }
        }
    }
}
