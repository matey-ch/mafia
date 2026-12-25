package com.serg.mafia.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serg.mafia.model.GameViewModel

@Composable
fun DealScreen(vm: GameViewModel) {
    val s = vm.s
    val player = s.players.getOrNull(s.dealIndex) ?: return
    var held by remember(s.dealIndex) { mutableStateOf(false) }
    var seen by rememberSaveable(s.dealIndex) { mutableStateOf(false) }
    val showRoleLabel = t("show_role")
    val progress = (s.dealIndex + 1) / s.players.size.coerceAtLeast(1).toFloat()

    Screen(
        title = t("deal_title"),
        subtitle = t("deal_sub", s.dealIndex + 1, s.players.size),
        bottom = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (s.dealIndex > 0) {
                    GhostButton(t("back"), Modifier.weight(1f)) {
                        held = false
                        vm.dealBack()
                    }
                }
                BigButton(
                    if (seen) t("memorized") else t("look_first"),
                    Modifier.weight(2f),
                    enabled = seen,
                ) {
                    held = false
                    vm.dealNext()
                }
            }
        },
    ) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = Gold,
                trackColor = Surface2,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "${player.id + 1}. ${player.name}",
                style = MaterialTheme.typography.headlineMedium,
                color = Gold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (held) Surface2 else Surface1)
                    .border(
                        width = 1.5.dp,
                        color = if (held) factionColor(player.role.faction).copy(alpha = 0.65f) else Gold.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(22.dp),
                    )
                    .pointerInput(s.dealIndex) {
                        detectTapGestures(
                            onPress = {
                                held = true
                                seen = true
                                tryAwaitRelease()
                                held = false
                            },
                        )
                    }
                    .semantics {
                        customActions = listOf(
                            CustomAccessibilityAction(showRoleLabel) {
                                seen = true
                                true
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Crossfade(
                    targetState = held,
                    animationSpec = if (held) tween(150) else snap(),
                    label = "role-reveal",
                ) { revealed ->
                    if (!revealed) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp),
                        ) {
                            Icon(
                                Icons.Filled.TouchApp,
                                contentDescription = null,
                                tint = Gold.copy(alpha = 0.85f),
                                modifier = Modifier.size(52.dp),
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(t("role_hidden"), color = Gold, fontSize = 20.sp)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                t("hold_to_see"),
                                color = Muted,
                                textAlign = TextAlign.Center,
                                fontSize = 15.sp,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(t("release_hides"), color = Muted, fontSize = 12.sp)
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(16.dp),
                        ) {
                            RolePortraitCard(player.role, size = 200)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                t(player.role.hintKey),
                                color = Color(0xFFEDE7F2),
                                textAlign = TextAlign.Center,
                                fontSize = 15.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}
