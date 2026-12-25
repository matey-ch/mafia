package com.serg.mafia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.text.input.ImeAction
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

/** Вибір гравця на конкретне місце: пошук із живим випадаючим списком або ввід нового вручну. */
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
    val query = typed.trim()
    val filteredRoster = remember(roster, query, takenNames, currentName) {
        if (query.isEmpty()) {
            roster
        } else {
            val q = query.lowercase()
            roster
                .filter { it.lowercase().contains(q) }
                .sortedWith(
                    compareBy<String>(
                        { !(it.lowercase().startsWith(q)) },
                        { it in takenNames && it != currentName },
                        { it.lowercase() },
                    ),
                )
        }
    }
    val hasExactMatch = query.isNotEmpty() && roster.any { it.equals(query, ignoreCase = true) }

    WideDialog(
        title = t("pick_seat_title", seatIndex + 1),
        onDismiss = onDismiss,
        footer = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(t("seat_clear"), Modifier.weight(1f)) { onPick("") }
                BigButton(t("close"), Modifier.weight(1f), color = Surface2, onClick = onDismiss)
            }
        },
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it },
                label = { Text(t("roster_search_label")) },
                singleLine = true,
                trailingIcon = if (typed.isNotEmpty()) {
                    {
                        IconButton(onClick = { typed = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = t("cancel"), tint = Muted)
                        }
                    }
                } else null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (query.isNotEmpty()) {
                            val exact = roster.firstOrNull { it.equals(query, ignoreCase = true) }
                            val chosen = exact ?: query
                            if (chosen !in takenNames || chosen == currentName) onPick(chosen)
                        }
                    },
                ),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    if (query.isNotEmpty()) onPick(query)
                },
                enabled = query.isNotEmpty(),
            ) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = t("add"),
                    tint = if (query.isNotEmpty()) Gold else Muted,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        // Живий випадаючий список підказок за введеним ім'ям
        if (query.isNotEmpty() && !hasExactMatch) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Gold.copy(alpha = 0.16f))
                    .border(1.dp, Gold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .clickable { onPick(query) }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = Gold, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    t("roster_add_typed", query),
                    color = Gold,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        when {
            roster.isEmpty() -> {
                Text(t("roster_empty_hint"), color = Muted, fontSize = 12.sp)
            }
            filteredRoster.isEmpty() -> {
                Text(t("roster_no_matches"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
            }
            else -> {
                if (query.isEmpty()) {
                    Text(t("roster_pick_hint"), color = Moon, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Surface1)
                        .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                        .padding(4.dp),
                ) {
                    LazyColumn(Modifier.heightIn(max = 300.dp)) {
                        items(filteredRoster, key = { it }) { name ->
                            val isCurrent = name == currentName
                            val isTaken = name in takenNames && !isCurrent
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (isCurrent) Gold.copy(alpha = 0.18f) else Surface2)
                                    .clickable(enabled = !isTaken) { onPick(name) }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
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
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                when {
                                    isCurrent -> Icon(Icons.Filled.Check, contentDescription = null, tint = Gold, modifier = Modifier.size(18.dp))
                                    isTaken -> Text(t("already_seated"), color = Muted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Керування загальним списком гравців (додати / перейменувати / видалити). */
@Composable
fun RosterDialog(vm: GameViewModel, onDismiss: () -> Unit) {
    var newName by remember { mutableStateOf("") }
    var editingName by remember { mutableStateOf<String?>(null) }
    var editText by remember { mutableStateOf("") }

    WideDialog(
        title = t("roster_title"),
        onDismiss = onDismiss,
        footer = { BigButton(t("ok"), color = Surface2, onClick = onDismiss) },
    ) {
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
            LazyColumn(Modifier.heightIn(max = 380.dp)) {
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

/** Турнірна таблиця: вкладка 1 — бали ФІІМ (тільки класика), вкладка 2 — статистика за всі ігри. */
@Composable
fun StandingsDialog(vm: GameViewModel, onDismiss: () -> Unit) {
    val classicRows = vm.standings
    val allRows = vm.overallStats
    var showAll by remember { mutableStateOf(false) }
    var selectedClassic by remember { mutableStateOf<PlayerStanding?>(null) }
    var selectedStat by remember { mutableStateOf<com.serg.mafia.model.OverallPlayerStat?>(null) }

    WideDialog(
        title = t("standings_title"),
        subtitle = if (showAll) t("stats_hint") else t("standings_hint"),
        onDismiss = onDismiss,
        footer = {
            BigButton(t("close"), color = Surface2, onClick = onDismiss)
        },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Surface2)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (!showAll) Gold else Color.Transparent)
                    .clickable { showAll = false }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    t("tab_classic_points"),
                    color = if (!showAll) Ink else Muted,
                    fontWeight = if (!showAll) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.sp,
                    maxLines = 1,
                )
            }
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (showAll) Gold else Color.Transparent)
                    .clickable { showAll = true }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    t("tab_all_stats"),
                    color = if (showAll) Ink else Muted,
                    fontWeight = if (showAll) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.sp,
                    maxLines = 1,
                )
            }
        }

        if (!showAll) {
            if (classicRows.isEmpty()) {
                Text(t("standings_empty"), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(classicRows, key = { _, r -> r.name }) { idx, r ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (idx == 0) Gold.copy(alpha = 0.14f) else Surface2)
                                .clickable { selectedClassic = r }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (idx < 3) Gold.copy(alpha = 0.25f) else Surface1),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "${idx + 1}",
                                    color = if (idx < 3) Gold else Muted,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    r.name,
                                    color = Color(0xFFEDE7F2),
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    t("standings_row_sub", r.games, r.wins, r.losses, r.draws),
                                    color = Muted,
                                    fontSize = 12.sp,
                                )
                            }
                            Text(
                                formatPoints(r.totalPoints),
                                color = Gold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                            )
                        }
                    }
                }
            }
        } else {
            if (allRows.isEmpty()) {
                Text(t("stats_empty"), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(allRows, key = { _, r -> r.name }) { idx, r ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (idx == 0) Gold.copy(alpha = 0.14f) else Surface2)
                                .clickable { selectedStat = r }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (idx < 3) Gold.copy(alpha = 0.25f) else Surface1),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "${idx + 1}",
                                    color = if (idx < 3) Gold else Muted,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    r.name,
                                    color = Color(0xFFEDE7F2),
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    t("stats_row_sub", r.classicGames, r.nonClassicGames, r.wins, r.losses, r.draws),
                                    color = Muted,
                                    fontSize = 11.sp,
                                )
                            }
                            Text(
                                t("stats_winrate", r.winRatePercent),
                                color = ManiacTeam,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                            )
                        }
                    }
                }
            }
        }
    }

    selectedClassic?.let { r ->
        WideDialog(
            title = r.name,
            onDismiss = { selectedClassic = null },
            footer = {
                BigButton(t("ok"), color = Surface2, onClick = { selectedClassic = null })
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
        }
    }

    selectedStat?.let { r ->
        WideDialog(
            title = r.name,
            onDismiss = { selectedStat = null },
            footer = {
                BigButton(t("ok"), color = Surface2, onClick = { selectedStat = null })
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatLine(t("st_games"), "${r.games} (${r.wins}/${r.losses}/${r.draws})")
                StatLine(t("badge_classic"), "${r.classicGames}", Gold)
                StatLine(t("badge_nonclassic"), "${r.nonClassicGames}", Moon)
                StatLine(t("stats_detail_win_red"), "${r.winsRed}", RedTeamLight)
                StatLine(t("stats_detail_win_black"), "${r.winsBlack}", BlackTeam)
                StatLine(t("tab_all_stats"), t("stats_winrate", r.winRatePercent), ManiacTeam)
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String, valueColor: Color = Color(0xFFEDE7F2)) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Surface2)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(label, color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = valueColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Історія завершених партій із переглядом ролей, журналу, протоколу та експортом/імпортом у файл. */
@Composable
fun HistoryDialog(vm: GameViewModel, onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var openLog by remember { mutableStateOf<GameRecord?>(null) }
    var openProtocol by remember { mutableStateOf<GameRecord?>(null) }
    var deleteConfirm by remember { mutableStateOf<GameRecord?>(null) }
    var statusMsg by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    val exportOkMsg = t("export_ok")
    val exportErrMsg = t("export_err")
    val importErrMsg = t("import_err")
    val lang = LocalLang.current

    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = runCatching {
            val json = vm.exportBackupJson()
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            } ?: error("no stream")
        }.isSuccess
        statusMsg = if (ok) exportOkMsg to true else exportErrMsg to false
    }

    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val res = runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { inp ->
                inp.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("no stream")
            vm.importBackupJson(raw).getOrThrow()
        }
        statusMsg = res.fold(
            onSuccess = { (games, players) -> tr(lang, "import_ok", games, players) to true },
            onFailure = { importErrMsg to false },
        )
    }

    WideDialog(
        title = t("history_title"),
        onDismiss = onDismiss,
        footer = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton(t("export_btn"), Modifier.weight(1f)) {
                        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                        exportLauncher.launch("mafia-history-$stamp.json")
                    }
                    GhostButton(t("import_btn"), Modifier.weight(1f)) {
                        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    }
                }
                BigButton(t("close"), color = Surface2, onClick = onDismiss)
            }
        },
    ) {
        statusMsg?.let { (msg, ok) ->
            Text(
                msg,
                color = if (ok) ManiacTeam else ErrorRed,
                fontSize = 12.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background((if (ok) ManiacTeam else ErrorRed).copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
        if (vm.history.isEmpty()) {
            Text(t("history_empty"), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
        } else {
            LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Surface2),
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(title, color = color, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                        Text(
                                            if (rec.isNonClassic) t("badge_nonclassic") else t("badge_classic"),
                                            color = if (rec.isNonClassic) Moon else Gold,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background((if (rec.isNonClassic) Moon else Gold).copy(alpha = 0.16f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                    Text(formatDate(rec.timestampMs) + " · " + rec.players.size, color = Muted, fontSize = 12.sp)
                                }
                                IconButton(onClick = { deleteConfirm = rec }) {
                                    Icon(Icons.Filled.Delete, contentDescription = t("remove"), tint = ErrorRed, modifier = Modifier.size(20.dp))
                                }
                            }
                            if (!rec.isNonClassic && rec.bestMovePlayerName != null && rec.bestMoveSeats.isNotEmpty()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    t("history_bm", rec.bestMovePlayerName, rec.bestMoveSeats.joinToString()),
                                    color = Gold,
                                    fontSize = 12.sp,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GhostButton(t("history_log_btn"), Modifier.weight(1f)) { openLog = rec }
                                if (!rec.isNonClassic) {
                                    GhostButton(t("protocol_btn"), Modifier.weight(1f)) { openProtocol = rec }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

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
    WideDialog(
        title = title,
        onDismiss = onDismiss,
        footer = {
            BigButton(t("close"), color = Surface2, onClick = onDismiss)
        },
    ) {
        LazyColumn(Modifier.heightIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            items(log) { entry ->
                val line = formatLogLine(entry)
                val isSection = line.startsWith("—")
                Text(
                    line,
                    color = if (isSection) Gold else Color(0xFFEDE7F2),
                    fontWeight = if (isSection) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = if (isSection) 8.dp else 2.dp, bottom = 2.dp),
                )
            }
        }
    }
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

    WideDialog(
        title = t("protocol_title"),
        subtitle = t("protocol_judge_sum", formatPoints(totalJudge)),
        onDismiss = onDismiss,
        footer = {
            BigButton(t("ok"), color = Surface2, onClick = onDismiss)
        },
    ) {
        if (totalJudge > 2.8 + 1e-9) {
            Text(
                t("protocol_judge_sum", formatPoints(totalJudge)),
                color = ErrorRed,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        LazyColumn(Modifier.heightIn(max = 440.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(record.players, key = { it.seat }) { p ->
                val pts = record.gameTotalWithoutComp(p)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Surface2)
                        .clickable { editingPlayerSeat = p.seat }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${p.seat}. ${p.name}",
                            color = Color(0xFFEDE7F2),
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            t(p.role.titleKey) +
                                (if (p.removedByFoulOrDq) " · −0.8" else "") +
                                (if (p.ppkOffender) " · ППК −1.0" else ""),
                            color = factionColor(p.role.faction),
                            fontSize = 12.sp,
                        )
                    }
                    Text(
                        formatPoints(pts),
                        color = Gold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                    )
                }
            }
        }
    }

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

    WideDialog(
        title = "${player.seat}. ${player.name}",
        subtitle = "${t(player.role.titleKey)} · ${t("st_base")}: ${formatPoints(record.basePoints(player))} · ${t("st_bm")}: ${formatPoints(record.bestMoveBonus(player))}",
        onDismiss = onDismiss,
        footer = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${t("st_total")}: ${formatPoints(record.gameTotalWithoutComp(player))}",
                    color = Gold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    modifier = Modifier.weight(1f),
                )
                BigButton(t("ok"), modifier = Modifier.width(120.dp), color = Blood, onClick = onDismiss)
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                Text(t("proto_judge_blocked"), color = ErrorRed, fontSize = 12.sp)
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
                    .clip(RoundedCornerShape(10.dp))
                    .background(Surface2)
                    .defaultMinSize(minHeight = 46.dp)
                    .clickable(role = SemanticsRole.Checkbox) {
                        onUpdate(player.copy(ppkOffender = !player.ppkOffender))
                    }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = player.ppkOffender,
                    onCheckedChange = null,
                    colors = CheckboxDefaults.colors(checkedColor = Blood),
                )
                Spacer(Modifier.width(6.dp))
                Text(t("proto_ppk_offender"), color = Color(0xFFEDE7F2), fontSize = 14.sp)
            }
        }
    }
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
