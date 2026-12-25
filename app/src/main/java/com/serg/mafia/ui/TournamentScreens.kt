package com.serg.mafia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serg.mafia.model.GamePlayerRecord
import com.serg.mafia.model.GameRecord
import com.serg.mafia.model.GameViewModel
import com.serg.mafia.model.LogEntry
import com.serg.mafia.model.PlayerStanding
import com.serg.mafia.model.formatPoints
import com.serg.mafia.model.winnerKey
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** Форматує запис журналу, переводячи ключі ролей всередині args (наприклад, log_deal_role). */
@Composable
fun formatLogLine(entry: LogEntry): String {
    val resolvedArgs = entry.args.map { arg ->
        if (arg is String && arg.startsWith("role_")) t(arg) else arg
    }
    return t(entry.key, *resolvedArgs.toTypedArray())
}

private fun formatDate(ms: Long): String {
    if (ms <= 0L) return "—"
    return SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(ms))
}

/** Вибір гравця на конкретне місце 1..10: зі списку або ввід нового вручну. */
@Composable
fun PickSeatPlayerDialog(
    seatIndex: Int,
    currentName: String,
    roster: List<String>,
    takenNames: Set<String>,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    var typed by remember(seatIndex) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text(t("pick_seat_title", seatIndex + 1), color = Gold) },
        text = {
            Column {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        label = { Text(t("new_player_name")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (typed.isNotBlank()) {
                                onPick(typed.trim())
                            }
                        },
                        enabled = typed.isNotBlank(),
                    ) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = t("add"),
                            tint = if (typed.isNotBlank()) Gold else Muted,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (roster.isEmpty()) {
                    Text(t("roster_empty_hint"), color = Muted, fontSize = 12.sp)
                } else {
                    Text(t("roster_pick_hint"), color = Moon, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    LazyColumn(Modifier.heightIn(max = 280.dp)) {
                        items(roster, key = { it }) { name ->
                            val isCurrent = name == currentName
                            val isTaken = name in takenNames && !isCurrent
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            isCurrent -> Gold.copy(alpha = 0.18f)
                                            else -> Surface2
                                        },
                                    )
                                    .clickable(enabled = !isTaken) { onPick(name) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    name,
                                    color = when {
                                        isCurrent -> Gold
                                        isTaken -> Muted.copy(alpha = 0.55f)
                                        else -> Color(0xFFEDE7F2)
                                    },
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                when {
                                    isCurrent -> Icon(Icons.Filled.Check, contentDescription = null, tint = Gold)
                                    isTaken -> Text(t("already_seated"), color = Muted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(t("close"), color = Muted) }
        },
        dismissButton = {
            TextButton(onClick = { onPick("") }) { Text(t("seat_clear"), color = ErrorRed) }
        },
    )
}

/** Керування загальним списком гравців (додати / перейменувати / видалити). */
@Composable
fun RosterDialog(vm: GameViewModel, onDismiss: () -> Unit) {
    var newName by remember { mutableStateOf("") }
    var editingName by remember { mutableStateOf<String?>(null) }
    var editText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text(t("roster_title"), color = Gold) },
        text = {
            Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text(t("new_player_name")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            vm.addPlayerToRoster(newName)
                            newName = ""
                        },
                        enabled = newName.isNotBlank(),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = t("add"), tint = Gold)
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (vm.roster.isEmpty()) {
                    Text(t("roster_empty_hint"), color = Muted, fontSize = 13.sp)
                } else {
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(vm.roster, key = { it }) { name ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Surface2)
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    name,
                                    color = Color(0xFFEDE7F2),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                IconButton(
                                    onClick = {
                                        editingName = name
                                        editText = name
                                    },
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = t("rename"), tint = Moon, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { vm.removePlayerFromRoster(name) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = t("remove"), tint = ErrorRed, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(t("ok"), color = Gold) }
        },
    )

    editingName?.let { old ->
        AlertDialog(
            onDismissRequest = { editingName = null },
            containerColor = Surface1,
            title = { Text(t("rename_player"), color = Gold) },
            text = {
                OutlinedTextField(
                    value = editText,
                    onValueChange = { editText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.renameRosterPlayer(old, editText)
                        editingName = null
                    },
                ) { Text(t("ok"), color = Gold) }
            },
            dismissButton = {
                TextButton(onClick = { editingName = null }) { Text(t("cancel"), color = Muted) }
            },
        )
    }
}

/** Турнірна таблиця за офіційними правилами ФІІМ (§8.1–§8.8). */
@Composable
fun StandingsDialog(vm: GameViewModel, onDismiss: () -> Unit) {
    val rows = vm.standings
    var selected by remember { mutableStateOf<PlayerStanding?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text(t("standings_title"), color = Gold) },
        text = {
            Column {
                Text(t("standings_hint"), color = Muted, fontSize = 11.sp)
                Spacer(Modifier.height(8.dp))
                if (rows.isEmpty()) {
                    Text(t("standings_empty"), color = Muted, fontSize = 13.sp)
                } else {
                    LazyColumn(Modifier.heightIn(max = 420.dp)) {
                        itemsIndexed(rows, key = { _, r -> r.name }) { idx, r ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (idx == 0) Gold.copy(alpha = 0.14f) else Surface2)
                                    .clickable { selected = r }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(if (idx < 3) Gold.copy(alpha = 0.25f) else Surface1),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("${idx + 1}", color = if (idx < 3) Gold else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        r.name,
                                        color = Color(0xFFEDE7F2),
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        t("standings_row_sub", r.games, r.wins, r.losses, r.draws),
                                        color = Muted,
                                        fontSize = 11.sp,
                                    )
                                }
                                Text(
                                    formatPoints(r.totalPoints),
                                    color = Gold,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(t("close"), color = Gold) }
        },
    )

    selected?.let { r ->
        AlertDialog(
            onDismissRequest = { selected = null },
            containerColor = Surface1,
            title = { Text(r.name, color = Gold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatLine(t("st_total"), formatPoints(r.totalPoints), Gold)
                    StatLine(t("st_games"), "${r.games} (${r.wins}/${r.losses}/${r.draws})")
                    StatLine(t("st_base"), formatPoints(r.basePoints))
                    StatLine(t("st_bm"), formatPoints(r.bestMovePoints))
                    StatLine(t("st_judge"), formatPoints(r.judgeBonus))
                    StatLine(t("st_comp"), formatPoints(r.compensationPoints))
                    StatLine(t("st_penalties"), if (r.penaltiesTotal > 0) "-${formatPoints(r.penaltiesTotal)}" else "0.0", ErrorRed)
                    StatLine(t("st_don_sheriff_wins"), "${r.winsAsDonOrSheriff}")
                    StatLine(t("st_night1_kills"), "${r.firstNightKillsAsRed}")
                }
            },
            confirmButton = {
                TextButton(onClick = { selected = null }) { Text(t("ok"), color = Gold) }
            },
        )
    }
}

@Composable
private fun StatLine(label: String, value: String, valueColor: Color = Color(0xFFEDE7F2)) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = valueColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Історія завершених партій із переглядом ролей, повного логу та редагуванням протоколу. */
@Composable
fun HistoryDialog(vm: GameViewModel, onDismiss: () -> Unit) {
    var openLog by remember { mutableStateOf<GameRecord?>(null) }
    var openProtocol by remember { mutableStateOf<GameRecord?>(null) }
    var deleteConfirm by remember { mutableStateOf<GameRecord?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text(t("history_title"), color = Gold) },
        text = {
            if (vm.history.isEmpty()) {
                Text(t("history_empty"), color = Muted, fontSize = 13.sp)
            } else {
                LazyColumn(Modifier.heightIn(max = 440.dp)) {
                    items(vm.history, key = { it.id }) { rec ->
                        val title = when {
                            rec.isDraw -> t("win_draw")
                            rec.winner != null -> t(winnerKey(rec.winner))
                            else -> t("game_over")
                        }
                        val color = when {
                            rec.isDraw -> Moon
                            rec.winner != null -> factionColor(rec.winner)
                            else -> Gold
                        }
                        Card(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Surface2),
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(title, color = color, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        Text(formatDate(rec.timestampMs), color = Muted, fontSize = 11.sp)
                                    }
                                    IconButton(onClick = { deleteConfirm = rec }) {
                                        Icon(Icons.Filled.Delete, contentDescription = t("remove"), tint = ErrorRed, modifier = Modifier.size(18.dp))
                                    }
                                }
                                if (rec.bestMovePlayerName != null && rec.bestMoveSeats.isNotEmpty()) {
                                    Text(
                                        t("history_bm", rec.bestMovePlayerName, rec.bestMoveSeats.joinToString()),
                                        color = Gold,
                                        fontSize = 11.sp,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    GhostButton(t("history_log_btn"), Modifier.weight(1f)) { openLog = rec }
                                    GhostButton(t("protocol_btn"), Modifier.weight(1f)) { openProtocol = rec }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(t("close"), color = Gold) }
        },
    )

    openLog?.let { rec ->
        GameLogDialog(
            title = t("journal_title"),
            log = rec.log,
            onDismiss = { openLog = null },
        )
    }

    openProtocol?.let { rec ->
        ProtocolDialog(
            record = rec,
            onSave = { updated ->
                vm.updateGameRecord(updated)
                openProtocol = updated
            },
            onDismiss = { openProtocol = null },
        )
    }

    deleteConfirm?.let { rec ->
        AlertDialog(
            onDismissRequest = { deleteConfirm = null },
            containerColor = Surface1,
            title = { Text(t("delete_game_title"), color = Color(0xFFEDE7F2)) },
            text = { Text(t("delete_game_body"), color = Muted) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteGameRecord(rec.id)
                    deleteConfirm = null
                }) { Text(t("delete_yes"), color = ErrorRed) }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirm = null }) { Text(t("cancel"), color = Gold) }
            },
        )
    }
}

/** Діалог перегляду повного логу будь-якої партії. */
@Composable
fun GameLogDialog(
    title: String,
    log: List<LogEntry>,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text(title, color = Gold) },
        text = {
            LazyColumn(Modifier.heightIn(max = 460.dp)) {
                items(log) { entry ->
                    val line = formatLogLine(entry)
                    Text(
                        line,
                        color = if (line.startsWith("—")) Gold else Color(0xFFEDE7F2),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(t("close"), color = Gold) }
        },
    )
}

/** Редактор післяігрового протоколу: дод. бали судді (§8.3), штрафи (§8.4–8.6), ППК. */
@Composable
fun ProtocolDialog(
    record: GameRecord,
    onSave: (GameRecord) -> Unit,
    onDismiss: () -> Unit,
) {
    var editingPlayerSeat by remember { mutableStateOf<Int?>(null) }
    val totalJudge = record.totalJudgeBonusAwarded

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text(t("protocol_title"), color = Gold) },
        text = {
            Column {
                Text(
                    t("protocol_judge_sum", formatPoints(totalJudge)),
                    color = if (totalJudge > 2.8 + 1e-9) ErrorRed else Muted,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(6.dp))
                LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(record.players, key = { it.seat }) { p ->
                        val pts = record.gameTotalWithoutComp(p)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Surface2)
                                .clickable { editingPlayerSeat = p.seat }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${p.seat}. ${p.name}",
                                    color = Color(0xFFEDE7F2),
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    t(p.role.titleKey) +
                                        (if (p.removedByFoulOrDq) " · −0.8" else "") +
                                        (if (p.ppkOffender) " · ППК −1.0" else ""),
                                    color = factionColor(p.role.faction),
                                    fontSize = 11.sp,
                                )
                            }
                            Text(
                                formatPoints(pts),
                                color = Gold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(t("ok"), color = Gold) }
        },
    )

    editingPlayerSeat?.let { seat ->
        val p = record.players.firstOrNull { it.seat == seat } ?: return@let
        EditPlayerProtocolDialog(
            record = record,
            player = p,
            onUpdate = { updatedP ->
                val updated = record.copy(
                    players = record.players.map { if (it.seat == seat) updatedP else it },
                )
                onSave(updated)
            },
            onDismiss = { editingPlayerSeat = null },
        )
    }
}

@Composable
private fun EditPlayerProtocolDialog(
    record: GameRecord,
    player: GamePlayerRecord,
    onUpdate: (GamePlayerRecord) -> Unit,
    onDismiss: () -> Unit,
) {
    val judgeDisabled = (record.isDraw && player.aliveAtEnd) || player.ppkOffender

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text("${player.seat}. ${player.name}", color = Gold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "${t(player.role.titleKey)} · ${t("st_base")}: ${formatPoints(record.basePoints(player))} · ${t("st_bm")}: ${formatPoints(record.bestMoveBonus(player))}",
                    color = Muted,
                    fontSize = 12.sp,
                )
                MiniStepperRow(
                    label = t("proto_judge_bonus"),
                    valueText = formatPoints(if (judgeDisabled) 0.0 else player.judgeBonus),
                    canMinus = !judgeDisabled && player.judgeBonus >= 0.09,
                    canPlus = !judgeDisabled && player.judgeBonus <= 1.41,
                    onMinus = {
                        val next = ((player.judgeBonus - 0.1) * 10).roundToInt() / 10.0
                        onUpdate(player.copy(judgeBonus = next.coerceAtLeast(0.0)))
                    },
                    onPlus = {
                        val next = ((player.judgeBonus + 0.1) * 10).roundToInt() / 10.0
                        onUpdate(player.copy(judgeBonus = next.coerceAtMost(1.5)))
                    },
                )
                if (judgeDisabled) {
                    Text(t("proto_judge_blocked"), color = ErrorRed, fontSize = 11.sp)
                }
                MiniStepperRow(
                    label = t("proto_small_penalty"),
                    valueText = "${player.smallPenalties}",
                    canMinus = player.smallPenalties > 0,
                    canPlus = true,
                    onMinus = { onUpdate(player.copy(smallPenalties = (player.smallPenalties - 1).coerceAtLeast(0))) },
                    onPlus = { onUpdate(player.copy(smallPenalties = player.smallPenalties + 1)) },
                )
                MiniStepperRow(
                    label = t("proto_large_penalty"),
                    valueText = "${player.largePenalties}",
                    canMinus = player.largePenalties > 0,
                    canPlus = true,
                    onMinus = { onUpdate(player.copy(largePenalties = (player.largePenalties - 1).coerceAtLeast(0))) },
                    onPlus = { onUpdate(player.copy(largePenalties = player.largePenalties + 1)) },
                )
                MiniStepperRow(
                    label = t("proto_disc_penalty"),
                    valueText = formatPoints(player.disciplinaryPenalty),
                    canMinus = player.disciplinaryPenalty >= 0.09,
                    canPlus = player.disciplinaryPenalty <= 4.91,
                    onMinus = {
                        val next = ((player.disciplinaryPenalty - 0.1) * 10).roundToInt() / 10.0
                        onUpdate(player.copy(disciplinaryPenalty = next.coerceAtLeast(0.0)))
                    },
                    onPlus = {
                        val next = ((player.disciplinaryPenalty + 0.1) * 10).roundToInt() / 10.0
                        onUpdate(player.copy(disciplinaryPenalty = next.coerceAtMost(5.0)))
                    },
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 40.dp)
                        .clickable(role = SemanticsRole.Checkbox) {
                            onUpdate(player.copy(ppkOffender = !player.ppkOffender))
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = player.ppkOffender,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(checkedColor = Blood),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(t("proto_ppk_offender"), color = Color(0xFFEDE7F2), fontSize = 13.sp)
                }
                Text(
                    "${t("st_total")}: ${formatPoints(record.gameTotalWithoutComp(player))}",
                    color = Gold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(t("ok"), color = Gold) }
        },
    )
}

@Composable
private fun MiniStepperRow(
    label: String,
    valueText: String,
    canMinus: Boolean,
    canPlus: Boolean,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color(0xFFEDE7F2), fontSize = 13.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = onMinus, enabled = canMinus) {
            Icon(Icons.Filled.Remove, contentDescription = null, tint = if (canMinus) Gold else Muted)
        }
        Text(valueText, color = Gold, fontWeight = FontWeight.Bold, modifier = Modifier.width(42.dp))
        IconButton(onClick = onPlus, enabled = canPlus) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = if (canPlus) Gold else Muted)
        }
    }
}
