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
        FirstNightStep.MAFIA_INTRO -> s.players.filter { it.role.isBlack }
        FirstNightStep.SHERIFF_MARK -> s.holders(Role.SHERIFF)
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
                        FirstNightStep.MAFIA_INTRO -> t("step_label_mafia_intro")
                        FirstNightStep.SHERIFF_MARK -> t("step_label_sheriff")
                        FirstNightStep.FREE_SEATING -> t("step_label_seating")
                    }
                },
                activeIndex = s.firstNightStepIndex,
            )
            Spacer(Modifier.height(14.dp))
            when (step) {
                FirstNightStep.MAFIA_INTRO -> RolePortraitCard(Role.MAFIA, size = 96, showTitle = false)
                FirstNightStep.SHERIFF_MARK -> RolePortraitCard(Role.SHERIFF, size = 96, showTitle = false)
                FirstNightStep.FREE_SEATING -> Box(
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
