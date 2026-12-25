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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
    var rulesOpen by remember { mutableStateOf(false) }
    var pickingSeat by remember { mutableStateOf<Int?>(null) }

    Screen(
        title = t("setup_title"),
        subtitle = t("fiim_setup_sub"),
        bottom = {
            BigButton(t("deal_roles")) { vm.startDeal() }
        },
    ) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                }
            }
            item {
                SectionCard(
                    title = t("seating_title"),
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
                    // Компактна сітка 2×5: усі 10 місць видно без довгої прокрутки!
                    for (row in 0 until 5) {
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val left = row
                            val right = row + 5
                            SeatChip(left, setup.names[left], Modifier.weight(1f)) { pickingSeat = left }
                            SeatChip(right, setup.names[right], Modifier.weight(1f)) { pickingSeat = right }
                        }
                    }
                }
            }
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

    pickingSeat?.let { seat ->
        val taken = setup.names
            .mapIndexedNotNull { idx, n -> if (idx != seat) n else null }
            .toSet()
        PickSeatPlayerDialog(
            seatIndex = seat,
            currentName = setup.names[seat],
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
