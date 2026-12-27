package com.serg.mafia.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serg.mafia.audio.PhaseMode
import com.serg.mafia.audio.Track
import com.serg.mafia.model.GameViewModel

/** Шпаргалка ведущего: хто є хто і що вже сталося. */
@Composable
fun CheatSheetDialog(vm: GameViewModel, onDismiss: () -> Unit) {
    val s = vm.s
    var showLog by remember { mutableStateOf(false) }

    WideDialog(
        title = if (showLog) t("journal_title") else t("cheatsheet"),
        subtitle = if (showLog) null else "${t("alive_count", s.alivePlayers.size)} / ${s.players.size} · ${t("cheatsheet_hint")}",
        onDismiss = onDismiss,
        footer = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(
                    if (showLog) t("roles") else t("journal"),
                    Modifier.weight(1f),
                ) { showLog = !showLog }
                BigButton(t("close"), Modifier.weight(1f), color = Surface2, onClick = onDismiss)
            }
        },
    ) {
        if (showLog) {
            LazyColumn(Modifier.heightIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(s.log) { entry ->
                    val line = formatLogLine(entry)
                    val isSection = line.startsWith("—")
                    Text(
                        line,
                        color = if (isSection) Gold else Color(0xFFEDE7F2),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = if (isSection) 8.dp else 2.dp, bottom = 2.dp),
                    )
                }
            }
        } else {
            LazyColumn(Modifier.heightIn(max = 540.dp)) {
                items(s.players, key = { it.id }) { p ->
                    PlayerRow(
                        player = p,
                        badge = t(p.role.titleKey),
                        badgeColor = factionColor(p.role.faction),
                        dimmed = !p.alive,
                        compact = true,
                    )
                }
            }
        }
    }
}

/** Библиотека ведущего и назначение музыки на фазы. */
@Composable
fun MusicSettingsDialog(vm: GameViewModel, onDismiss: () -> Unit) {
    val music = LocalMusic.current
    val timers = vm.s.setup.timers
    var phasePicker by remember { mutableStateOf<Track?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris -> if (!uris.isNullOrEmpty()) music.addFiles(uris) }

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri -> uri?.let { music.addFolder(it) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text(t("music"), color = Gold) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(t("timer_sounds_section"), color = Moon, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                TimerSoundToggleRow(
                    label = t("timer_sound_day"),
                    subtitle = t("timer_sound_vibrate_note"),
                    checked = timers.daySoundEnabled,
                ) {
                    vm.updateTimers(timers.copy(daySoundEnabled = it))
                }
                Spacer(Modifier.height(6.dp))
                TimerSoundToggleRow(
                    label = t("timer_sound_night"),
                    subtitle = t("timer_sound_vibrate_note"),
                    checked = timers.nightSoundEnabled,
                ) {
                    vm.updateTimers(timers.copy(nightSoundEnabled = it))
                }

                Spacer(Modifier.height(14.dp))
                Text(t("music_default_hint"), color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))

                Text(t("phase_music"), color = Moon, fontSize = 13.sp)
                Track.entries.forEach { track ->
                    val mode = music.mode(track)
                    val chosen = music.phaseTracks(track)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Surface2)
                            .clickable(role = Role.Button) { phasePicker = track }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(t(track.titleKey), color = Color(0xFFEDE7F2), modifier = Modifier.weight(1f))
                        Text(
                            when (mode) {
                                PhaseMode.SILENCE -> t("mode_silence")
                                PhaseMode.BUILTIN -> t("mode_builtin")
                                PhaseMode.LIBRARY -> t("mode_library", chosen.size)
                            },
                            color = if (mode == PhaseMode.SILENCE) Muted else Gold,
                            fontSize = 13.sp,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(t("music_library"), color = Moon, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton(t("add_files"), Modifier.weight(1f)) {
                        filePicker.launch(arrayOf("audio/*"))
                    }
                    GhostButton(t("add_folder"), Modifier.weight(1f)) { folderPicker.launch(null) }
                }
                if (music.library.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(t("music_lib_empty"), color = Muted, fontSize = 12.sp)
                } else {
                    val removeDesc = t("remove")
                    LazyColumn(Modifier.heightIn(max = 220.dp)) {
                        items(music.library, key = { it.uri }) { item ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    item.name,
                                    color = Color(0xFFEDE7F2),
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = { music.removeFromLibrary(item) },
                                    modifier = Modifier.semantics { contentDescription = removeDesc },
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = null, tint = ErrorRed)
                                }
                            }
                        }
                    }
                    TextButton(onClick = { music.clearLibrary() }) {
                        Text(t("clear_library"), color = ErrorRed, fontSize = 13.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(t("ok"), color = Gold) }
        },
    )

    phasePicker?.let { track ->
        PhaseMusicDialog(track) { phasePicker = null }
    }
}

/** Что играет в конкретной фазе: тишина, встроенный трек или отмеченные свои. */
@Composable
private fun PhaseMusicDialog(track: Track, onDismiss: () -> Unit) {
    val music = LocalMusic.current
    val mode = music.mode(track)
    val selected = music.selection(track)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text(t("choose_for", t(track.titleKey)), color = Gold) },
        text = {
            Column {
                ModeRow(t("pick_silence"), mode == PhaseMode.SILENCE) {
                    music.setMode(track, PhaseMode.SILENCE)
                }
                ModeRow(t("pick_builtin"), mode == PhaseMode.BUILTIN) {
                    music.setMode(track, PhaseMode.BUILTIN)
                }
                if (music.library.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(t("from_library"), color = Moon, fontSize = 13.sp)
                    LazyColumn(Modifier.heightIn(max = 300.dp)) {
                        items(music.library, key = { it.uri }) { item ->
                            val on = item.uri in selected
                            ModeRow(item.name, on && mode == PhaseMode.LIBRARY) {
                                music.toggleForPhase(track, item.uri)
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.height(8.dp))
                    Text(t("music_lib_empty"), color = Muted, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(t("ok"), color = Gold) }
        },
    )
}

@Composable
private fun ModeRow(label: String, active: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) Gold.copy(alpha = 0.18f) else Surface2)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = if (active) Gold else Color(0xFFEDE7F2),
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (active) Icon(Icons.Filled.Check, contentDescription = null, tint = Gold)
    }
}
