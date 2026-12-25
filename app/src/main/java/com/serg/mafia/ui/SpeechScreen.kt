package com.serg.mafia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serg.mafia.audio.Sfx
import com.serg.mafia.model.GameViewModel
import com.serg.mafia.model.Phase

@Composable
fun SpeechScreen(vm: GameViewModel, intro: Boolean) {
    val s = vm.s
    val music = LocalMusic.current
    val speaker = s.speakerId?.let { s.playerOrNull(it) } ?: return
    val seconds = if (intro) s.setup.introSpeechSeconds else s.setup.daySpeechSeconds
    var nominateOpen by remember { mutableStateOf(false) }
    var nomTableOpen by remember { mutableStateOf(false) }

    Screen(
        title = if (intro) t("intro_day_title") else t("day_title", s.dayNumber),
        subtitle = if (intro) t("intro_day_sub", seconds) else t("day_sub", seconds),
        bottom = {
            Column {
                if (!intro) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GhostButton(t("nominate"), Modifier.weight(1f)) { nominateOpen = true }
                        GhostButton(t("who_nominated_short"), Modifier.weight(1f)) {
                            nomTableOpen = true
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GhostButton(t("back"), Modifier.weight(1f)) { vm.speechBack() }
                    BigButton(t("speech_done"), Modifier.weight(2f)) { vm.finishSpeech() }
                }
            }
        },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Surface1)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(t("speaks"), color = Muted, fontSize = 13.sp)
                    Text(
                        "${speaker.id + 1}. ${speaker.name}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Gold,
                    )
                    if (speaker.fouls > 0) {
                        Text(t("fouls_of", speaker.fouls), color = ErrorRed, fontSize = 13.sp)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            SpeechTimer(
                totalSeconds = seconds,
                key = "${s.phase}-${s.dayNumber}-${speaker.id}",
                onFinished = { music.sfx(Sfx.TIMEUP) },
            )
            Spacer(Modifier.height(16.dp))
            if (!intro && s.candidates.isNotEmpty()) {
                Text(t("on_vote"), color = Moon, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                    s.candidates.forEach { candidateId ->
                        val by = s.nominatedBy(candidateId)
                        PlayerRow(
                            player = s.player(candidateId),
                            badge = "${by.size}",
                            badgeColor = Blood,
                            trailing = t("nominated_by", by.joinToString { s.player(it).name }),
                            onClick = { vm.cancelNomination(candidateId) },
                        )
                    }
                }
            } else if (!intro) {
                Text(t("nobody_nominated"), color = Muted, fontSize = 13.sp)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                t("speeches_left", s.speechQueue().size),
                color = Muted,
                fontSize = 12.sp,
            )
        }
    }

    if (nominateOpen) {
        PickPlayerDialog(
            title = t("who_nominates", speaker.name),
            players = s.alivePlayers.filter { it.id != speaker.id },
            selectedId = s.nominationsBy[speaker.id],
            onClear = if (s.nominationsBy.containsKey(speaker.id)) {
                { vm.clearNomination(speaker.id); nominateOpen = false }
            } else {
                null
            },
            onDismiss = { nominateOpen = false },
            onPick = { id ->
                vm.nominate(speaker.id, id)
                nominateOpen = false
            },
        )
    }
    if (nomTableOpen) {
        NominationTableDialog(vm) { nomTableOpen = false }
    }
}

/** Остання промова гравця, який вибув (уночі, на голосуванні чи за фолами — навіть якщо гра завершується). */
@Composable
fun LastSpeechScreen(vm: GameViewModel) {
    val s = vm.s
    val music = LocalMusic.current
    val speakerId = s.lastSpeechQueue.getOrNull(s.lastSpeechIndex) ?: s.speakerId ?: return
    val player = s.playerOrNull(speakerId) ?: return
    val seconds = s.setup.daySpeechSeconds
    val sub = if (s.lastSpeechQueue.size > 1) {
        t("last_speech_sub", s.lastSpeechIndex + 1, s.lastSpeechQueue.size)
    } else {
        t(player.deathReasonKey ?: "out_mark")
    }

    Screen(
        title = t("last_speech_title"),
        subtitle = sub,
        bottom = {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GhostButton(t("back"), Modifier.weight(1f)) { vm.lastSpeechBack() }
                BigButton(t("speech_done"), Modifier.weight(2f)) { vm.finishLastSpeech() }
            }
        },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (s.winner != null || s.alivePlayers.isEmpty()) {
                Text(
                    t("game_ended_after_speech"),
                    color = Gold,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Gold.copy(alpha = 0.14f))
                        .padding(12.dp),
                )
                Spacer(Modifier.height(14.dp))
            }
            if (player.deathReasonKey == "death_night") {
                RolePortraitCard(player.role, size = 120, showTitle = true)
                Spacer(Modifier.height(12.dp))
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Surface1)
                    .padding(vertical = 16.dp, horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(t("last_speech_label"), color = Muted, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${player.id + 1}. ${player.name}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Gold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        t(player.deathReasonKey ?: "out_mark"),
                        color = ErrorRed,
                        fontSize = 13.sp,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            SpeechTimer(
                totalSeconds = seconds,
                key = "last-${s.dayNumber}-${s.nightNumber}-${player.id}",
                onFinished = { music.sfx(Sfx.TIMEUP) },
            )
        }
    }
}

@Composable
fun PickPlayerDialog(
    title: String,
    players: List<com.serg.mafia.model.Player>,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
    selectedId: Int? = null,
    onClear: (() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text(title, color = Color(0xFFEDE7F2)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 400.dp)) {
                items(players, key = { it.id }) { p ->
                    PlayerRow(
                        player = p,
                        selected = p.id == selectedId,
                        onClick = { onPick(p.id) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(t("cancel"), color = Muted) }
        },
        dismissButton = onClear?.let { clear ->
            { TextButton(onClick = clear) { Text(t("remove"), color = ErrorRed) } }
        },
    )
}

/** Таблица «кто кого выставил»: у каждого игрока за столом свой записанный выбор. */
@Composable
fun NominationTableDialog(vm: GameViewModel, onDismiss: () -> Unit) {
    val s = vm.s
    var picking by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text(t("nomination_table"), color = Gold) },
        text = {
            Column {
                Text(
                    t("nomination_table_hint"),
                    color = Muted,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(s.alivePlayers, key = { it.id }) { p ->
                        val target = s.nominationsBy[p.id]
                        PlayerRow(
                            player = p,
                            trailing = target?.let { t("arrow_to", s.player(it).name) } ?: t("nobody"),
                            trailingColor = if (target != null) Gold else Muted,
                            onClick = { picking = p.id },
                            extra = {
                                if (target != null) {
                                    IconButton(onClick = { vm.clearNomination(p.id) }) {
                                        Icon(Icons.Filled.Close, contentDescription = t("remove"), tint = Moon)
                                    }
                                }
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(t("ok"), color = Gold) }
        },
    )

    picking?.let { byId ->
        PickPlayerDialog(
            title = t("who_nominates", s.player(byId).name),
            players = s.alivePlayers.filter { it.id != byId },
            selectedId = s.nominationsBy[byId],
            onClear = if (s.nominationsBy.containsKey(byId)) {
                { vm.clearNomination(byId); picking = null }
            } else {
                null
            },
            onDismiss = { picking = null },
            onPick = { id ->
                vm.nominate(byId, id)
                picking = null
            },
        )
    }
}

/** Фолы: порог пропуску промови та порог вибування задаються перед грою. */
@Composable
fun FoulDialog(vm: GameViewModel, onDismiss: () -> Unit) {
    val s = vm.s
    val skipAt = s.setup.foulsToSkipSpeech
    val killAt = s.setup.foulsToKill.coerceAtLeast(1)
    var foulConfirmId by remember { mutableStateOf<Int?>(null) }

    val ruleText = if (skipAt > 0) {
        t("fouls_rule_dynamic", skipAt, killAt)
    } else {
        t("fouls_rule_no_skip", killAt)
    }

    // Показываем живых и выбывших по фолам (чтобы случайный финальный фол можно было откатить).
    val shown = s.players.filter { it.alive || it.deathReasonKey == "death_fouls" }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text(t("fouls_title"), color = Color(0xFFEDE7F2)) },
        text = {
            Column {
                Text(
                    ruleText,
                    color = Muted,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(shown, key = { it.id }) { p ->
                        PlayerRow(
                            player = p,
                            badge = if (p.fouls > 0) "${p.fouls}" else null,
                            badgeColor = Blood,
                            trailing = when {
                                !p.alive -> t("foul_out")
                                p.speechSkipPending -> t("foul_skip")
                                else -> null
                            },
                            onClick = if (p.alive) {
                                {
                                    if (p.fouls + 1 >= killAt) {
                                        foulConfirmId = p.id
                                    } else {
                                        vm.addFoul(p.id)
                                    }
                                }
                            } else {
                                null
                            },
                            extra = {
                                if (p.fouls > 0) {
                                    IconButton(onClick = { vm.removeFoul(p.id) }) {
                                        Icon(Icons.Filled.Remove, contentDescription = t("foul_minus"), tint = Moon)
                                    }
                                }
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(t("ok"), color = Gold) }
        },
    )

    // Подтверждение перед смертью игрока за фолами
    foulConfirmId?.let { pid ->
        val pp = s.player(pid)
        val nextCount = pp.fouls + 1
        AlertDialog(
            onDismissRequest = { foulConfirmId = null },
            containerColor = Surface1,
            title = { Text(t("foul_out_confirm_title", nextCount), color = Color(0xFFEDE7F2)) },
            text = { Text(t("foul_out_confirm_body", pp.name, nextCount), color = Muted) },
            confirmButton = {
                TextButton(onClick = { vm.addFoul(pid); foulConfirmId = null }) {
                    Text(t("foul3_confirm_yes"), color = ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { foulConfirmId = null }) {
                    Text(t("cancel"), color = Gold)
                }
            },
        )
    }
}

/** Экран-заглушка на случай, если круг речей закончился в неожиданной фазе. */
@Composable
fun EmptySpeechScreen(vm: GameViewModel) {
    Screen(
        title = t("round_done"),
        bottom = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(t("back"), Modifier.weight(1f)) { vm.speechBack() }
                BigButton(
                    if (vm.s.phase == Phase.DAY) t("to_vote") else t("to_night"),
                    Modifier.weight(2f),
                ) {
                    vm.finishSpeech()
                }
            }
        },
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(t("all_spoke"), color = Muted)
        }
    }
}
