package com.serg.mafia.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serg.mafia.model.GameViewModel

@Composable
fun SetupScreen(vm: GameViewModel) {
    val setup = vm.s.setup
    var rosterOpen by remember { mutableStateOf(false) }
    var standingsOpen by remember { mutableStateOf(false) }
    var historyOpen by remember { mutableStateOf(false) }
    var timersOpen by remember { mutableStateOf(false) }
    var rulesOpen by remember { mutableStateOf(false) }
    var pickingSeat by remember { mutableStateOf<Int?>(null) }

    Screen(
        title = t("setup_title"),
        subtitle = if (setup.nonClassic) t("nonclassic_sub") else t("fiim_setup_sub"),
        bottom = {
            BigButton(t("deal_roles")) { vm.startDeal() }
        },
    ) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                // Перемикач режиму: Класичний (ФІІМ) / Некласичний
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Surface1)
                        .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ModeTab(
                        label = t("mode_classic"),
                        active = !setup.nonClassic,
                        modifier = Modifier.weight(1f),
                    ) { vm.updateSetup { it.copy(nonClassic = false) } }
                    ModeTab(
                        label = t("mode_nonclassic"),
                        active = setup.nonClassic,
                        modifier = Modifier.weight(1f),
                    ) { vm.updateSetup { it.copy(nonClassic = true) } }
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    QuickActionTile(
                        icon = Icons.Filled.People,
                        label = t("roster_btn"),
                        count = vm.roster.size,
                        modifier = Modifier.weight(1f),
                    ) { rosterOpen = true }
                    QuickActionTile(
                        icon = Icons.Filled.Leaderboard,
                        label = t("standings_btn"),
                        count = vm.standings.size,
                        modifier = Modifier.weight(1f),
                    ) { standingsOpen = true }
                    QuickActionTile(
                        icon = Icons.Filled.History,
                        label = t("history_btn"),
                        count = vm.history.size,
                        modifier = Modifier.weight(1f),
                    ) { historyOpen = true }
                    QuickActionTile(
                        icon = Icons.Filled.Timer,
                        label = t("timers_btn"),
                        count = 0,
                        modifier = Modifier.weight(1f),
                    ) { timersOpen = true }
                }
            }
            if (setup.nonClassic) {
                item {
                    SectionCard(t("nonclassic_roles_title")) {
                        val names = setup.seatNames
                        val total = setup.playerCount
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            // Загальна кількість гравців
                            ConfigCountRow(
                                label = t("nonclassic_total_players"),
                                value = total,
                                minValue = setup.fixedNonCivCount.coerceAtLeast(3),
                                maxValue = 30,
                                valueColor = Gold,
                            ) { nextTotal ->
                                vm.updateSetup { it.copy(totalPlayers = nextTotal) }
                            }
                            // Дон — завжди 1
                            FixedRoleRow(t("role_don"), "1", t("nonclassic_don_fixed"), BlackTeam)
                            // Перевірка Дона на Шерифа (можна вимкнути в некласиці)
                            ToggleRoleRow(t("nonclassic_don_check"), t("hint_don_check"), setup.hasDonCheck, BlackTeam) { on ->
                                vm.updateSetup { it.copy(hasDonCheck = on) }
                            }
                            // Мафія — від 0 до половини гравців
                            ConfigCountRow(
                                label = t("role_mafia"),
                                value = setup.activeMafiaCount,
                                minValue = 0,
                                maxValue = setup.maxMafia.coerceAtMost((total - (setup.fixedNonCivCount - setup.activeMafiaCount)).coerceAtLeast(0)),
                                valueColor = BlackTeam,
                            ) { nextMafia ->
                                vm.updateSetup { it.copy(mafiaCount = nextMafia) }
                            }
                            // Шериф (0..1)
                            ToggleRoleRow(t("role_sheriff"), null, setup.hasSheriff, Gold) { on ->
                                vm.updateSetup { it.copy(hasSheriff = on) }
                            }
                            // Лікар (0..1)
                            ToggleRoleRow(t("role_doctor"), t("hint_doctor"), setup.hasDoctor, RedTeamLight) { on ->
                                vm.updateSetup { it.copy(hasDoctor = on) }
                            }
                            // Месник / маніяк (0..1)
                            ToggleRoleRow(t("role_avenger"), t("hint_avenger"), setup.hasAvenger, RedTeamLight) { on ->
                                vm.updateSetup { it.copy(hasAvenger = on) }
                            }
                            // Три метелики (кожен 0..1) з поясненнями
                            ToggleRoleRow(t("role_butterfly_red"), t("hint_butterfly_red"), setup.hasButterflyRed, RedTeamLight) { on ->
                                vm.updateSetup { it.copy(hasButterflyRed = on) }
                            }
                            ToggleRoleRow(t("role_butterfly_black"), t("hint_butterfly_black"), setup.hasButterflyBlack, BlackTeam) { on ->
                                vm.updateSetup { it.copy(hasButterflyBlack = on) }
                            }
                            ToggleRoleRow(t("role_butterfly_mafia"), t("hint_butterfly_mafia"), setup.hasButterflyMafia, BlackTeam) { on ->
                                vm.updateSetup { it.copy(hasButterflyMafia = on) }
                            }
                            // Мирний — ЗАВЖДИ останнім, змінює загальну кількість за столом
                            ConfigCountRow(
                                label = t("role_civilian"),
                                subtitle = t("nonclassic_auto_civ"),
                                value = setup.civilianCount,
                                minValue = 0,
                                maxValue = (30 - setup.fixedNonCivCount).coerceAtLeast(0),
                                valueColor = RedTeamLight,
                            ) { nextCiv ->
                                vm.updateSetup { it.copy(totalPlayers = it.fixedNonCivCount + nextCiv) }
                            }
                            Spacer(Modifier.height(6.dp))
                            // Порядок першого мовця дня
                            Text(t("day_start_title"), color = Moon, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Surface2)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                com.serg.mafia.model.DayStartOrder.entries.forEach { order ->
                                    val active = setup.dayStartOrder == order
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (active) Gold else Color.Transparent)
                                            .clickable { vm.updateSetup { it.copy(dayStartOrder = order) } }
                                            .padding(vertical = 7.dp, horizontal = 4.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            t(order.titleKey),
                                            color = if (active) Ink else Muted,
                                            fontSize = 11.sp,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                            maxLines = 2,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(t("nonclassic_no_points_note"), color = Muted, fontSize = 11.sp)
                            @Suppress("UNUSED_VARIABLE")
                            val _unused = names
                        }
                    }
                }
            }
            item {
                val seatNames = setup.seatNames
                val n = seatNames.size
                SectionCard(
                    title = if (setup.nonClassic) t("seating_title_any", n) else t("seating_title"),
                    action = {
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Surface2)
                                .clickable { vm.shuffleSeats() }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Shuffle, contentDescription = null, tint = Gold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(t("shuffle_seats"), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    },
                ) {
                    // Компактна сітка в 2 стовпці для будь-якої кількості гравців
                    val rows = (n + 1) / 2
                    for (row in 0 until rows) {
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val left = row
                            val right = row + rows
                            SeatChip(left, seatNames[left], Modifier.weight(1f)) { pickingSeat = left }
                            if (right < n) {
                                SeatChip(right, seatNames[right], Modifier.weight(1f)) { pickingSeat = right }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            if (!setup.nonClassic) {
                item {
                    SectionCard(t("composition")) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            setup.roleCounts.forEach { (role, count) ->
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Surface2)
                                        .padding(vertical = 10.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        "$count",
                                        color = factionColor(role.faction),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        t(role.titleKey).split(" ").first(),
                                        color = Color(0xFFEDE7F2),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(t("fiim_table_note"), color = Muted, fontSize = 12.sp)
                    }
                }
                item {
                    Card(
                        Modifier
                            .fillMaxWidth()
                            .clickable { rulesOpen = !rulesOpen },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Surface1),
                        border = BorderStroke(1.dp, CardBorder),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    t("fiim_rules_summary_title"),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Gold,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    if (rulesOpen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = if (rulesOpen) t("hide_rules") else t("show_rules"),
                                    tint = Muted,
                                )
                            }
                            if (rulesOpen) {
                                Spacer(Modifier.height(8.dp))
                                RuleLine(t("fiim_rule_night1"))
                                RuleLine(t("fiim_rule_day"))
                                RuleLine(t("fiim_rule_fouls"))
                                RuleLine(t("fiim_rule_vote"))
                                RuleLine(t("fiim_rule_best_move"))
                                RuleLine(t("fiim_rule_draw"))
                            }
                        }
                    }
                }
            }
        }
    }

    pickingSeat?.let { seat ->
        val seatNames = setup.seatNames
        val taken = seatNames
            .mapIndexedNotNull { idx, n -> if (idx != seat) n else null }
            .toSet()
        PickSeatPlayerDialog(
            seatIndex = seat,
            currentName = seatNames.getOrElse(seat) { "" },
            roster = vm.roster,
            takenNames = taken,
            onDismiss = { pickingSeat = null },
            onPick = { chosen ->
                vm.selectPlayerForSeat(seat, chosen)
                pickingSeat = null
            },
        )
    }

    if (rosterOpen) RosterDialog(vm) { rosterOpen = false }
    if (standingsOpen) StandingsDialog(vm) { standingsOpen = false }
    if (historyOpen) HistoryDialog(vm) { historyOpen = false }
    if (timersOpen) TimersDialog(vm) { timersOpen = false }
}

@Composable
private fun ModeTab(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) Gold else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (active) Ink else Muted,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            fontSize = 13.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun FixedRoleRow(label: String, value: String, subtitle: String, color: Color) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Surface2)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Color(0xFFEDE7F2), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Muted, fontSize = 11.sp)
        }
        Text(value, color = color, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
private fun ToggleRoleRow(
    label: String,
    subtitle: String?,
    checked: Boolean,
    accent: Color,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (checked) accent.copy(alpha = 0.14f) else Surface2)
            .border(1.dp, if (checked) accent.copy(alpha = 0.55f) else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable { onToggle(!checked) }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = if (checked) accent else Color(0xFFEDE7F2), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Text(subtitle, color = Muted, fontSize = 11.sp, maxLines = 2)
            }
        }
        Text(
            if (checked) "1" else "0",
            color = if (checked) accent else Muted,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}

@Composable
private fun ConfigCountRow(
    label: String,
    value: Int,
    minValue: Int,
    maxValue: Int,
    valueColor: Color,
    subtitle: String? = null,
    onChange: (Int) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Surface2)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Color(0xFFEDE7F2), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) Text(subtitle, color = Muted, fontSize = 11.sp)
        }
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Surface1)
                .clickable(enabled = value > minValue) { onChange((value - 1).coerceAtLeast(minValue)) },
            contentAlignment = Alignment.Center,
        ) {
            Text("−", color = if (value > minValue) Gold else Muted, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        Text(
            "$value",
            color = valueColor,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.width(38.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Surface1)
                .clickable(enabled = value < maxValue) { onChange((value + 1).coerceAtMost(maxValue)) },
            contentAlignment = Alignment.Center,
        ) {
            Text("+", color = if (value < maxValue) Gold else Muted, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
    }
}

/** Налаштування тривалості таймерів перед грою (узагальнені для мафії та інших активних ролей). */
@Composable
private fun TimersDialog(vm: GameViewModel, onDismiss: () -> Unit) {
    val timers = vm.s.setup.timers
    WideDialog(
        title = t("timers_title"),
        onDismiss = onDismiss,
        footer = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(t("timers_reset"), Modifier.weight(1f)) { vm.resetTimers() }
                BigButton(t("ok"), Modifier.weight(1f), onClick = onDismiss)
            }
        },
    ) {
        LazyColumn(
            Modifier.fillMaxWidth().padding(bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                TimerSoundToggleRow(
                    label = t("timer_sound_day"),
                    subtitle = t("timer_sound_vibrate_note"),
                    checked = timers.daySoundEnabled,
                ) {
                    vm.updateTimers(timers.copy(daySoundEnabled = it))
                }
            }
            item {
                TimerSoundToggleRow(
                    label = t("timer_sound_night"),
                    subtitle = t("timer_sound_vibrate_note"),
                    checked = timers.nightSoundEnabled,
                ) {
                    vm.updateTimers(timers.copy(nightSoundEnabled = it))
                }
            }
            item {
                TimerStepperRow(t("timer_mafia_talk"), timers.mafiaTalkSeconds) {
                    vm.updateTimers(timers.copy(mafiaTalkSeconds = it))
                }
            }
            item {
                TimerStepperRow(t("timer_other_roles"), timers.otherRolesSeconds, step = 5) {
                    vm.updateTimers(timers.copy(otherRolesSeconds = it))
                }
            }
            item {
                TimerStepperRow(t("timer_free_seating"), timers.freeSeatingSeconds, step = 5) {
                    vm.updateTimers(timers.copy(freeSeatingSeconds = it))
                }
            }
            item {
                TimerStepperRow(t("timer_day1"), timers.day1SpeechSeconds) {
                    vm.updateTimers(timers.copy(day1SpeechSeconds = it))
                }
            }
            item {
                TimerStepperRow(t("timer_day"), timers.daySpeechSeconds) {
                    vm.updateTimers(timers.copy(daySpeechSeconds = it))
                }
            }
            item {
                TimerStepperRow(t("timer_revote"), timers.revoteSpeechSeconds) {
                    vm.updateTimers(timers.copy(revoteSpeechSeconds = it))
                }
            }
            item {
                TimerStepperRow(t("timer_last"), timers.lastSpeechSeconds) {
                    vm.updateTimers(timers.copy(lastSpeechSeconds = it))
                }
            }
            item {
                TimerStepperRow(t("timer_reduced"), timers.reducedFoulSeconds) {
                    vm.updateTimers(timers.copy(reducedFoulSeconds = it))
                }
            }
            item {
                TimerStepperRow(t("timer_best_move"), timers.bestMoveSeconds, step = 5) {
                    vm.updateTimers(timers.copy(bestMoveSeconds = it))
                }
            }
        }
    }
}

@Composable
private fun TimerSoundToggleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Surface2)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Color(0xFFEDE7F2), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Muted, fontSize = 11.sp)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Ink,
                checkedTrackColor = Gold,
                uncheckedThumbColor = Muted,
                uncheckedTrackColor = Surface1,
            ),
        )
    }
}

@Composable
private fun TimerStepperRow(
    label: String,
    seconds: Int,
    step: Int = 5,
    minSec: Int = 5,
    maxSec: Int = 300,
    onChange: (Int) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Surface2)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = Color(0xFFEDE7F2),
            fontSize = 13.sp,
            modifier = Modifier.weight(1f),
            maxLines = 2,
        )
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Surface1)
                .clickable(enabled = seconds > minSec) { onChange((seconds - step).coerceAtLeast(minSec)) },
            contentAlignment = Alignment.Center,
        ) {
            Text("−", color = if (seconds > minSec) Gold else Muted, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        Text(
            t("timers_sec", seconds),
            color = Gold,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.width(52.dp).padding(horizontal = 4.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Surface1)
                .clickable(enabled = seconds < maxSec) { onChange((seconds + step).coerceAtMost(maxSec)) },
            contentAlignment = Alignment.Center,
        ) {
            Text("+", color = if (seconds < maxSec) Gold else Muted, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    count: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Surface1)
            .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = Gold, modifier = Modifier.size(18.dp))
            if (count > 0) {
                Spacer(Modifier.width(4.dp))
                Text(
                    "$count",
                    color = Moon,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            color = Color(0xFFEDE7F2),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SeatChip(
    seatIndex: Int,
    name: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Surface2)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(Surface1),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "${seatIndex + 1}",
                color = Gold,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            name,
            color = Color(0xFFEDE7F2),
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun RuleLine(text: String) {
    Text(
        "• $text",
        color = Muted,
        fontSize = 13.sp,
        modifier = Modifier.padding(vertical = 2.dp),
    )
}

@Composable
private fun SectionCard(
    title: String,
    action: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Surface1),
        border = BorderStroke(1.dp, CardBorder),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Gold,
                    modifier = Modifier.weight(1f),
                )
                action?.invoke()
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}
