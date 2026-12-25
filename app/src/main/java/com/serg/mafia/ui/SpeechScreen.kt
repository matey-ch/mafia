package com.serg.mafia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonOff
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
import com.serg.mafia.model.Faction
import com.serg.mafia.model.FiimRules
import com.serg.mafia.model.GameViewModel

@Composable
fun SpeechScreen(vm: GameViewModel) {
    val s = vm.s
    val speaker = s.speakerId?.let { s.playerOrNull(it) } ?: return
    val seconds = when {
        s.currentSpeakerReduced -> s.setup.timers.reducedFoulSeconds
        s.dayNumber == 1 -> s.setup.timers.day1SpeechSeconds
        else -> s.setup.timers.daySpeechSeconds
    }
    var nominateOpen by remember { mutableStateOf(false) }
    var nomTableOpen by remember { mutableStateOf(false) }

    val alreadyNominatedByOthers = s.nominations
        .filter { it.byId != speaker.id }
        .map { it.targetId }
        .toSet()

    val myNomination = s.nominationOf(speaker.id)

    Screen(
        title = t("day_title", s.dayNumber),
        subtitle = if (s.skipVotesRemaining > 0) {
            t("day_sub_no_vote")
        } else {
            t("day_sub", seconds)
        },
        bottom = {
            Column {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (myNomination != null) {
                        BigButton(
                            t("nominated_chip", myNomination + 1),
                            Modifier.weight(1f),
                            color = Gold.copy(alpha = 0.25f),
                        ) { nominateOpen = true }
                    } else {
                        GhostButton(t("nominate"), Modifier.weight(1f)) { nominateOpen = true }
                    }
                    GhostButton(t("who_nominated_short"), Modifier.weight(1f)) {
                        nomTableOpen = true
                    }
                }
                Spacer(Modifier.height(8.dp))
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
            if (s.skipVotesRemaining > 0) {
                Text(
                    t("vote_cancelled_banner"),
                    color = Gold,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Gold.copy(alpha = 0.14f))
                        .padding(10.dp),
                )
                Spacer(Modifier.height(10.dp))
            }

            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Surface1)
                    .padding(vertical = 14.dp, horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(t("speaks"), color = Muted, fontSize = 13.sp)
                    Text(
                        "${speaker.id + 1}. ${speaker.name}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Gold,
                        textAlign = TextAlign.Center,
                    )
                    if (speaker.fouls > 0) {
                        Text(t("fouls_of", speaker.fouls), color = ErrorRed, fontSize = 13.sp)
                    }
                    if (s.currentSpeakerReduced) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            t("reduced_speech_note"),
                            color = Gold,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            if (s.currentSpeakerSkippedForFoul) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Surface2)
                        .padding(18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            t("foul3_skip_title"),
                            color = ErrorRed,
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            t("foul3_skip_hint"),
                            color = Muted,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                SpeechTimer(
                    totalSeconds = seconds,
                    key = "${s.phase}-${s.dayNumber}-${speaker.id}-${s.currentSpeakerReduced}-$seconds",
                    soundEnabled = s.setup.timers.daySoundEnabled,
                )
            }

            Spacer(Modifier.height(16.dp))
            if (s.nominations.isNotEmpty()) {
                Text(t("on_vote"), color = Moon, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                    s.nominations.forEachIndexed { idx, nom ->
                        val target = s.player(nom.targetId)
                        val by = s.player(nom.byId)
                        PlayerRow(
                            player = target,
                            badge = "#${idx + 1}",
                            badgeColor = Blood,
                            trailing = t("nominated_by", by.name),
                            extra = {
                                IconButton(onClick = { vm.clearNomination(nom.byId) }) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = t("remove"),
                                        tint = Muted,
                                    )
                                }
                            },
                        )
                    }
                }
            } else {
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
        PickNominationDialog(
            title = t("who_nominates", speaker.name),
            allPlayers = s.players,
            speakerId = speaker.id,
            alreadyNominatedByOthers = alreadyNominatedByOthers,
            selectedId = myNomination,
            onClear = if (myNomination != null) {
                { vm.clearNomination(speaker.id); nominateOpen = false }
            } else null,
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

/** Перестрілка (§4.4.12): по 30 секунд у порядку виставлення. */
@Composable
fun RevoteSpeechScreen(vm: GameViewModel) {
    val s = vm.s
    val music = LocalMusic.current
    val speakerId = s.voteCandidates.getOrNull(s.revoteSpeechIndex) ?: return
    val speaker = s.playerOrNull(speakerId) ?: return

    Screen(
        title = t("revote_title"),
        subtitle = t("revote_sub", s.revoteSpeechIndex + 1, s.voteCandidates.size),
        bottom = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(t("back"), Modifier.weight(1f)) { vm.revoteBack() }
                BigButton(
                    if (s.revoteSpeechIndex == s.voteCandidates.lastIndex) t("to_revote") else t("speech_done"),
                    Modifier.weight(2f),
                ) { vm.finishRevoteSpeech() }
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
                    .padding(vertical = 16.dp, horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(t("revote_speaks"), color = Muted, fontSize = 13.sp)
                    Text(
                        "${speaker.id + 1}. ${speaker.name}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Gold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            SpeechTimer(
                totalSeconds = s.setup.timers.revoteSpeechSeconds,
                key = "revote-${s.dayNumber}-${s.previousTieSet.size}-${speaker.id}-${s.setup.timers.revoteSpeechSeconds}",
                soundEnabled = s.setup.timers.daySoundEnabled,
            )
        }
    }
}

/** Останнє слово (§4.4.13, §4.5.4, §7.9): роль НЕ розкривається. */
@Composable
fun LastSpeechScreen(vm: GameViewModel) {
    val s = vm.s
    val speakerId = s.lastSpeechQueue.getOrNull(s.lastSpeechIndex) ?: s.speakerId ?: return
    val player = s.playerOrNull(speakerId) ?: return
    val sub = if (s.lastSpeechQueue.size > 1) {
        t("last_speech_sub", s.lastSpeechIndex + 1, s.lastSpeechQueue.size)
    } else {
        t(player.deathReasonKey ?: "out_mark")
    }

    Screen(
        title = t("last_speech_title"),
        subtitle = sub,
        bottom = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            if (s.winner != null || s.isDraw) {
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
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Surface1)
                    .padding(vertical = 20.dp, horizontal = 12.dp),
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
                    Text(t("role_not_revealed"), color = Muted, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(20.dp))
            SpeechTimer(
                totalSeconds = s.setup.timers.lastSpeechSeconds,
                key = "last-${s.dayNumber}-${s.nightNumber}-${player.id}-${s.setup.timers.lastSpeechSeconds}",
                soundEnabled = s.setup.timers.daySoundEnabled,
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

@Composable
fun PickNominationDialog(
    title: String,
    allPlayers: List<com.serg.mafia.model.Player>,
    speakerId: Int,
    alreadyNominatedByOthers: Set<Int>,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
    selectedId: Int? = null,
    onClear: (() -> Unit)? = null,
) {
    WideDialog(
        title = title,
        onDismiss = onDismiss,
        footer = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onClear != null) {
                    GhostButton(t("remove"), Modifier.weight(1f), onClick = onClear)
                }
                BigButton(t("cancel"), Modifier.weight(1f), color = Surface2, onClick = onDismiss)
            }
        },
    ) {
        SeatPickerGrid(
            players = allPlayers,
            isSelected = { it.id == selectedId },
            isEnabled = { it.alive && it.id != speakerId && it.id !in alreadyNominatedByOthers },
            accentColor = Gold,
            badgeFor = { p ->
                when {
                    !p.alive -> t("seat_dead") to Muted
                    p.id == speakerId -> t("seat_unavailable_self") to Muted
                    p.id in alreadyNominatedByOthers -> t("seat_unavailable_dup") to Blood
                    p.id == selectedId -> t("on_vote") to Gold
                    else -> null
                }
            },
            onSelect = onPick,
        )
    }
}

@Composable
fun NominationTableDialog(vm: GameViewModel, onDismiss: () -> Unit) {
    val s = vm.s
    var picking by remember { mutableStateOf<Int?>(null) }

    WideDialog(
        title = t("nomination_table"),
        subtitle = t("nomination_table_hint_fiim"),
        onDismiss = onDismiss,
        footer = { BigButton(t("ok"), onClick = onDismiss) },
    ) {
        LazyColumn(Modifier.heightIn(max = 420.dp)) {
            items(s.alivePlayers, key = { it.id }) { p ->
                val target = s.nominationOf(p.id)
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

    picking?.let { byId ->
        val taken = s.nominations.filter { it.byId != byId }.map { it.targetId }.toSet()
        PickNominationDialog(
            title = t("who_nominates", s.player(byId).name),
            allPlayers = s.players,
            speakerId = byId,
            alreadyNominatedByOthers = taken,
            selectedId = s.nominationOf(byId),
            onClear = if (s.nominationOf(byId) != null) {
                { vm.clearNomination(byId); picking = null }
            } else null,
            onDismiss = { picking = null },
            onPick = { id ->
                vm.nominate(byId, id)
                picking = null
            },
        )
    }
}

/** Фоли, дискваліфікація та ППК за офіційними правилами ФІІМ (§6). */
@Composable
fun FoulDialog(vm: GameViewModel, onDismiss: () -> Unit) {
    val s = vm.s
    var foulConfirmId by remember { mutableStateOf<Int?>(null) }
    var dqConfirmId by remember { mutableStateOf<Int?>(null) }
    var ppkConfirm by remember { mutableStateOf<Faction?>(null) }

    val shown = s.players

    WideDialog(
        title = t("fouls_title"),
        subtitle = t("fouls_rule_fiim"),
        onDismiss = onDismiss,
        footer = {
            Column {
                Text(t("ppk_label"), color = Muted, fontSize = 11.sp)
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton(t("ppk_red"), Modifier.weight(1f)) { ppkConfirm = Faction.RED }
                    GhostButton(t("ppk_black"), Modifier.weight(1f)) { ppkConfirm = Faction.BLACK }
                }
                Spacer(Modifier.height(6.dp))
                BigButton(t("ok"), color = Surface2, onClick = onDismiss)
            }
        },
    ) {
        LazyColumn(
            Modifier.heightIn(max = 500.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            items(shown, key = { it.id }) { p ->
                val canRemoveFoul = p.fouls > 0 && (p.alive || p.deathReasonKey == "death_fouls")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(Surface2.copy(alpha = if (p.alive) 1f else 0.45f))
                        .padding(start = 10.dp, end = 5.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${p.id + 1}. ${p.name}",
                            color = if (p.alive) Color(0xFFEDE7F2) else Muted.copy(alpha = 0.7f),
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            maxLines = 1,
                        )
                        val note = when {
                            !p.alive -> buildList {
                                add(t(p.deathReasonKey ?: "out_mark"))
                                if (p.fouls > 0) add(t("fouls_mark", p.fouls))
                            }.joinToString(" · ")
                            p.speechSkipPending -> t("foul_skip")
                            p.fouls > 0 -> t("fouls_mark", p.fouls)
                            else -> null
                        }
                        if (note != null) {
                            Text(
                                note,
                                color = when {
                                    !p.alive -> Muted.copy(alpha = 0.7f)
                                    p.fouls >= 3 -> ErrorRed
                                    else -> Gold
                                },
                                fontSize = 10.sp,
                                lineHeight = 11.sp,
                                maxLines = 1,
                            )
                        }
                    }
                    if (canRemoveFoul) {
                        Box(
                            Modifier
                                .size(width = 30.dp, height = 28.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(Surface1)
                                .clickable { vm.removeFoul(p.id) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.Remove,
                                contentDescription = t("foul_minus"),
                                tint = Moon,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    if (p.alive) {
                        Box(
                            Modifier
                                .height(28.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(Gold.copy(alpha = 0.16f))
                                .clickable {
                                    if (p.fouls + 1 >= FiimRules.FOULS_REMOVE) {
                                        foulConfirmId = p.id
                                    } else {
                                        vm.addFoul(p.id)
                                    }
                                }
                                .padding(horizontal = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("+1", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Box(
                            Modifier
                                .size(width = 30.dp, height = 28.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(ErrorRed.copy(alpha = 0.14f))
                                .clickable { dqConfirmId = p.id },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.PersonOff,
                                contentDescription = t("dq_player"),
                                tint = ErrorRed,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    foulConfirmId?.let { pid ->
        val pp = s.player(pid)
        AlertDialog(
            onDismissRequest = { foulConfirmId = null },
            containerColor = Surface1,
            title = { Text(t("foul_out_confirm_title", FiimRules.FOULS_REMOVE), color = Color(0xFFEDE7F2)) },
            text = { Text(t("foul_out_confirm_body_fiim", pp.name), color = Muted) },
            confirmButton = {
                TextButton(onClick = {
                    vm.addFoul(pid)
                    foulConfirmId = null
                    onDismiss()
                }) { Text(t("foul3_confirm_yes"), color = ErrorRed) }
            },
            dismissButton = {
                TextButton(onClick = { foulConfirmId = null }) { Text(t("cancel"), color = Gold) }
            },
        )
    }

    dqConfirmId?.let { pid ->
        val pp = s.player(pid)
        AlertDialog(
            onDismissRequest = { dqConfirmId = null },
            containerColor = Surface1,
            title = { Text(t("dq_confirm_title"), color = Color(0xFFEDE7F2)) },
            text = { Text(t("dq_confirm_body", pp.name), color = Muted) },
            confirmButton = {
                TextButton(onClick = {
                    vm.disqualifyPlayer(pid)
                    dqConfirmId = null
                    onDismiss()
                }) { Text(t("dq_player"), color = ErrorRed) }
            },
            dismissButton = {
                TextButton(onClick = { dqConfirmId = null }) { Text(t("cancel"), color = Gold) }
            },
        )
    }

    ppkConfirm?.let { offending ->
        AlertDialog(
            onDismissRequest = { ppkConfirm = null },
            containerColor = Surface1,
            title = { Text(t("ppk_confirm_title"), color = Color(0xFFEDE7F2)) },
            text = {
                Text(
                    t("ppk_confirm_body", t(factionKey(offending))),
                    color = Muted,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.awardOppositeTeamVictory(offending)
                    ppkConfirm = null
                    onDismiss()
                }) { Text(t("ppk_confirm_yes"), color = ErrorRed) }
            },
            dismissButton = {
                TextButton(onClick = { ppkConfirm = null }) { Text(t("cancel"), color = Gold) }
            },
        )
    }
}

@Composable
fun EmptySpeechScreen(vm: GameViewModel) {
    Screen(
        title = t("round_done"),
        bottom = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(t("back"), Modifier.weight(1f)) { vm.speechBack() }
                BigButton(t("next"), Modifier.weight(2f)) { vm.finishSpeech() }
            }
        },
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(t("all_spoke"), color = Muted)
        }
    }
}
