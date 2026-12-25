package com.serg.mafia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serg.mafia.model.GameViewModel

@Composable
fun SetupScreen(vm: GameViewModel) {
    val setup = vm.s.setup
    var namesOpen by remember { mutableStateOf(false) }

    Screen(
        title = t("setup_title"),
        subtitle = t("fiim_setup_sub"),
        bottom = {
            BigButton(t("deal_roles")) { vm.startDeal() }
        },
    ) {
        LazyColumn {
            item {
                SectionCard(t("composition")) {
                    setup.roleCounts.forEach { (role, count) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(factionColor(role.faction)),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(t(role.titleKey), color = Color(0xFFEDE7F2), modifier = Modifier.weight(1f))
                            Text("$count", color = Gold, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(t("fiim_table_note"), color = Muted, fontSize = 12.sp)
                }
            }
            item {
                SectionCard(t("fiim_rules_summary_title")) {
                    RuleLine(t("fiim_rule_night1"))
                    RuleLine(t("fiim_rule_day"))
                    RuleLine(t("fiim_rule_fouls"))
                    RuleLine(t("fiim_rule_vote"))
                    RuleLine(t("fiim_rule_best_move"))
                    RuleLine(t("fiim_rule_draw"))
                }
            }
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    GhostButton(if (namesOpen) t("hide_names") else t("set_names")) {
                        namesOpen = !namesOpen
                    }
                }
            }
            if (namesOpen) {
                itemsIndexed(setup.names) { index, name ->
                    OutlinedTextField(
                        value = name,
                        onValueChange = { vm.renamePlayer(index, it) },
                        label = { Text(t("player_n", index + 1)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    )
                }
            }
        }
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
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Surface1),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Gold)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}
