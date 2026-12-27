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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serg.mafia.model.FiimRules
import com.serg.mafia.model.GameViewModel
import com.serg.mafia.model.isRaiseForbidden
import com.serg.mafia.model.winnerKey

/** Ранок за ФІІМ (§4.5.4): роль убитого НЕ розкривається! */
@Composable
fun MorningScreen(vm: GameViewModel) {
    val s = vm.s
    val killedIds = s.lastNight.killedIds

    Screen(
        title = t("morning_title"),
        subtitle = t("morning_sub", s.nightNumber),
        bottom = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(t("back"), Modifier.weight(1f)) { vm.morningBack() }
                BigButton(
                    if (killedIds.isNotEmpty()) t("to_last_speech") else t("start_day"),
                    Modifier.weight(2f),
                ) { vm.startDay() }
            }
        },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(20.dp))
            if (killedIds.isEmpty()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Surface1)
                        .border(1.dp, Gold.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                        .padding(vertical = 28.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Gold.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.WbSunny, contentDescription = null, tint = Gold, modifier = Modifier.size(30.dp))
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            t("all_survived"),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Gold,
                            textAlign = TextAlign.Center,
                        )
                        if (s.idleNightCount > 0) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                t("idle_nights_mark", s.idleNightCount, FiimRules.DRAW_IDLE_NIGHTS),
                                color = Moon,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
            } else {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Surface1)
                        .border(1.dp, ErrorRed.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                        .padding(vertical = 26.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(ErrorRed.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.PersonOff, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(30.dp))
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (killedIds.size > 1) t("city_lost_many") else t("city_lost"),
                            color = Muted,
                            fontSize = 14.sp,
                        )
                        Spacer(Modifier.height(6.dp))
                        killedIds.forEach { kid ->
                            val p = s.player(kid)
                            Text(
                                "${p.id + 1}. ${p.name}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = ErrorRed,
                                textAlign = TextAlign.Center,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(t("role_not_revealed"), color = Muted, fontSize = 13.sp)
                    }
                }
                if (s.bestMovePicks.isNotEmpty() && s.bestMovePlayerId in killedIds) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        t("best_move_picked", s.bestMovePicks.sorted().joinToString { "${it + 1}" }),
                        color = Gold,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Gold.copy(alpha = 0.12f))
                            .border(1.dp, Gold.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(t("alive_count", s.alivePlayers.size), color = Muted, fontSize = 13.sp)
        }
    }
}

/** Голосування за ФІІМ (§4.4.4–4.4.12): строго в порядку виставлення, нічия → перестрілка / підйом. */
@Composable
fun VoteScreen(vm: GameViewModel) {
    val s = vm.s
    val leaders = vm.voteLeaders
    val candidates = s.voteCandidates
    val uncast = vm.uncastVotes
    var skipConfirmOpen by remember { mutableStateOf(false) }

    val primaryLabel = when {
        leaders.size == 1 -> t("expel", s.player(leaders[0]).name)
        leaders.size >= 2 && leaders == s.previousTieSet -> {
            if (isRaiseForbidden(s.alivePlayers.size, leaders.size)) {
                t("tie_to_night")
            } else {
                t("to_raise_vote")
            }
        }
        leaders.size >= 2 -> t("to_revote_speeches")
        else -> t("put_votes")
    }

    val aliveCount = s.alivePlayers.size.coerceAtLeast(1)
    val voteProgress = (vm.totalCastVotes / aliveCount.toFloat()).coerceIn(0f, 1f)

    val tieHint = when {
        leaders.size >= 2 && leaders == s.previousTieSet ->
            if (isRaiseForbidden(s.alivePlayers.size, leaders.size)) t("tie_next_night") else t("tie_next_raise")
        leaders.size >= 2 -> t("tie_next_revote")
        else -> null
    }

    Screen(
        title = if (s.previousTieSet.isNotEmpty()) t("revote_vote_title") else t("vote_title"),
        subtitle = t("vote_sub_counts", s.dayNumber, vm.totalCastVotes, s.alivePlayers.size),
        bottom = {
            Column {
                if (uncast > 0 && candidates.isNotEmpty()) {
                    BigButton(
                        t("assign_remaining_votes", uncast, s.player(candidates.last()).id + 1),
                        Modifier.fillMaxWidth(),
                        color = Gold.copy(alpha = 0.25f),
                    ) { vm.assignRemainingVotesToLast() }
                    Spacer(Modifier.height(6.dp))
                }
                if (tieHint != null) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Gold.copy(alpha = 0.14f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            t("tie") + leaders.joinToString { "${it + 1}. ${s.player(it).name}" },
                            color = Gold,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                        )
                        Text(tieHint, color = Color(0xFFEDE7F2), fontSize = 12.sp)
                    }
                }
                BigButton(
                    primaryLabel,
                    enabled = leaders.isNotEmpty(),
                ) { vm.submitVote() }
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GhostButton(t("back"), Modifier.weight(1f)) { vm.voteBack() }
                    GhostButton(t("nobody_out"), Modifier.weight(1f)) { skipConfirmOpen = true }
                }
            }
        },
    ) {
        Column(Modifier.fillMaxSize()) {
            androidx.compose.material3.LinearProgressIndicator(
                progress = { voteProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (uncast == 0) ManiacTeam else Gold,
                trackColor = Surface2,
            )
            Spacer(Modifier.height(10.dp))
            LazyColumn(Modifier.weight(1f)) {
                itemsIndexed(candidates, key = { _, id -> id }) { idx, id ->
                    val p = s.player(id)
                    val votes = s.votes[id] ?: 0
                    val isLeader = id in leaders
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isLeader) Blood.copy(alpha = 0.2f) else Surface1)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "#${idx + 1}  ${p.id + 1}. ${p.name}",
                                color = Color(0xFFEDE7F2),
                                fontWeight = FontWeight.Medium,
                            )
                            s.nominatedBy(id)?.let { byId ->
                                Text(
                                    t("nominated_by", s.player(byId).name),
                                    color = Muted,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                        VoteStep(false, t("vote_minus", p.name), enabled = votes > 0) {
                            vm.setVote(id, votes - 1)
                        }
                        Text(
                            "$votes",
                            color = if (isLeader) ErrorRed else Gold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            modifier = Modifier.width(44.dp),
                            textAlign = TextAlign.Center,
                        )
                        VoteStep(true, t("vote_plus", p.name), enabled = uncast > 0) {
                            vm.setVote(id, votes + 1)
                        }
                    }
                }
            }
        }
    }

    if (skipConfirmOpen) {
        AlertDialog(
            onDismissRequest = { skipConfirmOpen = false },
            containerColor = Surface1,
            title = { Text(t("nobody_out_confirm_title"), color = Color(0xFFEDE7F2)) },
            text = { Text(t("nobody_out_confirm_body"), color = Muted) },
            confirmButton = {
                TextButton(onClick = { vm.skipVote(); skipConfirmOpen = false }) {
                    Text(t("nobody_out"), color = ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { skipConfirmOpen = false }) {
                    Text(t("cancel"), color = Gold)
                }
            },
        )
    }
}

/** Голосування за підйом усіх кандидатів у повторній нічиїй (§4.4.12.3). */
@Composable
fun RaiseVoteScreen(vm: GameViewModel) {
    val s = vm.s
    val names = s.voteCandidates.joinToString { "${it + 1}. ${s.player(it).name}" }
    val alive = s.alivePlayers.size.coerceAtLeast(1)
    val needed = alive / 2 + 1
    val willLeave = s.raiseVotesFor >= needed

    Screen(
        title = t("raise_vote_title"),
        subtitle = t("raise_vote_sub", needed, alive),
        bottom = {
            Column {
                BigButton(
                    if (willLeave) t("raise_vote_out") else t("raise_vote_stay"),
                ) { vm.submitRaiseVote() }
                Spacer(Modifier.height(8.dp))
                GhostButton(t("back"), Modifier.fillMaxWidth()) { vm.raiseVoteBack() }
            }
        },
    ) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                t("raise_vote_question", names),
                color = Gold,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                VoteStep(false, t("vote_minus", t("raise_vote_title")), enabled = s.raiseVotesFor > 0) {
                    vm.setRaiseVotesFor(s.raiseVotesFor - 1)
                }
                Text(
                    "${s.raiseVotesFor}",
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (willLeave) ErrorRed else Gold,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                VoteStep(true, t("vote_plus", t("raise_vote_title")), enabled = s.raiseVotesFor < alive) {
                    vm.setRaiseVotesFor(s.raiseVotesFor + 1)
                }
            }
            Spacer(Modifier.height(16.dp))
            androidx.compose.material3.LinearProgressIndicator(
                progress = { (s.raiseVotesFor / needed.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (willLeave) Blood else Gold,
                trackColor = Surface2,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                t("raise_progress", s.raiseVotesFor, needed, alive),
                color = Muted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun VoteStep(
    isAdd: Boolean,
    contentDesc: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) Surface2 else Surface2.copy(alpha = 0.45f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (isAdd) Icons.Filled.Add else Icons.Filled.Remove,
            contentDescription = contentDesc,
            tint = if (enabled) Gold else Muted.copy(alpha = 0.5f),
        )
    }
}

@Composable
fun GameOverScreen(vm: GameViewModel) {
    val s = vm.s
    var protocolOpen by remember { mutableStateOf(false) }
    var logOpen by remember { mutableStateOf(false) }

    val heading = when {
        s.isDraw -> t("win_draw")
        s.winner != null -> t(winnerKey(s.winner))
        else -> t("game_over")
    }
    val headingColor = when {
        s.isDraw -> Moon
        s.winner != null -> factionColor(s.winner)
        else -> Gold
    }

    val record = vm.currentGameRecord

    Screen(
        title = t("game_over"),
        subtitle = if (s.setup.nonClassic) t("badge_nonclassic") + " · " + t("nonclassic_no_points_badge") else null,
        bottom = {
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton(t("history_log_btn"), Modifier.weight(1f)) { logOpen = true }
                    if (record != null && !record.isNonClassic) {
                        GhostButton(t("protocol_btn"), Modifier.weight(1f)) { protocolOpen = true }
                    }
                }
                Spacer(Modifier.height(8.dp))
                BigButton(t("new_game_same")) { vm.newGameSameTable() }
                if (s.lastSpeechQueue.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    GhostButton(t("back_to_last_speech"), Modifier.fillMaxWidth()) { vm.gameOverBack() }
                }
            }
        },
    ) {
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Text(
                    heading,
                    style = MaterialTheme.typography.headlineMedium,
                    color = headingColor,
                    modifier = Modifier.padding(bottom = if (s.ppkReason) 4.dp else 12.dp),
                )
                if (s.ppkReason) {
                    Text(t("ppk_result_note"), color = ErrorRed, fontSize = 13.sp, modifier = Modifier.padding(bottom = 12.dp))
                }
                if (!s.setup.nonClassic && s.bestMovePlayerId != null && s.bestMovePicks.isNotEmpty()) {
                    val bmPlayer = s.player(s.bestMovePlayerId)
                    val hits = s.bestMoveBlackHits
                    val bmPts = s.bestMoveBonus
                    val bonusText = if (bmPts > 0.0) "+${com.serg.mafia.model.formatPoints(bmPts)}" else "0"
                    Text(
                        t(
                            "best_move_result",
                            bmPlayer.name,
                            s.bestMovePicks.sorted().joinToString { "${it + 1}" },
                            hits,
                            bonusText,
                        ),
                        color = Gold,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Gold.copy(alpha = 0.12f))
                            .padding(10.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }
            items(s.players, key = { it.id }) { p ->
                val pRec = record?.players?.firstOrNull { it.seat == p.id + 1 }
                val pts = if (record != null && !record.isNonClassic && pRec != null) {
                    com.serg.mafia.model.formatPoints(record.gameTotalWithoutComp(pRec))
                } else null
                PlayerRow(
                    player = p,
                    badge = t(p.role.titleKey),
                    badgeColor = factionColor(p.role.faction),
                    trailing = pts ?: if (p.alive) t("survived") else null,
                    trailingColor = if (pts != null) Gold else Muted,
                )
            }
        }
    }

    if (logOpen) {
        GameLogDialog(
            title = t("journal_title"),
            log = s.log,
            onDismiss = { logOpen = false },
        )
    }

    if (protocolOpen && record != null) {
        ProtocolDialog(
            record = record,
            onSave = { updated -> vm.updateGameRecord(updated) },
            onDismiss = { protocolOpen = false },
        )
    }
}
