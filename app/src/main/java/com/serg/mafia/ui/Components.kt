package com.serg.mafia.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.serg.mafia.audio.MusicController
import com.serg.mafia.model.Player
import com.serg.mafia.model.Role
import kotlinx.coroutines.delay

val LocalMusic = staticCompositionLocalOf<MusicController> { error("music controller is not provided") }
val LocalHeaderActions = staticCompositionLocalOf<@Composable () -> Unit> { {} }
val CardBorder = Color(0xFF2D2638)

@Composable
fun Screen(
    title: String,
    subtitle: String? = null,
    bottom: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val headerActions = LocalHeaderActions.current
    Column(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        // Компактна верхня панель: іконки не стискають заголовок на вузькому екрані.
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                t("app_name").uppercase(),
                color = Gold.copy(alpha = 0.72f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
                modifier = Modifier.weight(1f),
            )
            headerActions()
        }
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            color = Color(0xFFEDE7F2),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.weight(1f)) { content() }
        if (bottom != null) {
            Spacer(Modifier.height(10.dp))
            bottom()
        }
        Spacer(Modifier.height(6.dp))
        MiniPlayer()
    }
}

/** Широкий зручний діалог для списків (фоли, таблиця, історія, протокол). */
@Composable
fun WideDialog(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    footer: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(22.dp),
            color = Surface1,
            border = BorderStroke(1.dp, CardBorder),
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleLarge, color = Gold)
                        if (subtitle != null) {
                            Text(subtitle, color = Muted, fontSize = 12.sp)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = t("close"), tint = Muted)
                    }
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = CardBorder)
                Spacer(Modifier.height(10.dp))
                Column(Modifier.weight(1f, fill = false), content = content)
                if (footer != null) {
                    Spacer(Modifier.height(10.dp))
                    footer()
                }
            }
        }
    }
}

/** Смужка етапів (наприклад, Стрільба · Дон · Шериф). */
@Composable
fun StepIndicatorBar(labels: List<String>, activeIndex: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEachIndexed { idx, label ->
            val active = idx == activeIndex
            val done = idx < activeIndex
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            when {
                                active -> Gold
                                done -> Gold.copy(alpha = 0.45f)
                                else -> Surface2
                            },
                        ),
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    label,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (active) Gold else Muted,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
fun BigButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Blood,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = Color.White,
            disabledContainerColor = Surface2,
            disabledContentColor = Muted,
        ),
    ) {
        Text(
            text,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun GhostButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 46.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (enabled) Color(0xFF42394E) else Color(0xFF282230)),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text,
            color = if (enabled) Color(0xFFD0C9DC) else Muted.copy(alpha = 0.5f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            softWrap = true,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun RolePortraitCard(role: Role, size: Int = 180, showTitle: Boolean = true) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Image(
            painter = painterResource(rolePortrait(role)),
            contentDescription = t(role.titleKey),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size.dp)
                .clip(RoundedCornerShape(20.dp))
                .border(2.dp, factionColor(role.faction).copy(alpha = 0.55f), RoundedCornerShape(20.dp)),
        )
        if (showTitle) {
            Spacer(Modifier.height(10.dp))
            Text(
                t(role.titleKey),
                style = MaterialTheme.typography.titleLarge,
                color = factionColor(role.faction),
            )
        }
    }
}

/** Строка гравця в списку: номер, ім'я, мітки стану, бейдж. */
@Composable
fun PlayerRow(
    player: Player,
    selected: Boolean = false,
    trailing: String? = null,
    trailingColor: Color = Muted,
    badge: String? = null,
    badgeColor: Color = Gold,
    dimmed: Boolean = false,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
    extra: @Composable (() -> Unit)? = null,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (compact) 2.dp else 3.dp)
            .alpha(if (dimmed || !player.alive) 0.45f else 1f)
            .then(
                if (onClick != null) {
                    Modifier.selectable(selected = selected, role = SemanticsRole.RadioButton) { onClick() }
                } else Modifier,
            ),
        shape = RoundedCornerShape(if (compact) 10.dp else 14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) Blood.copy(alpha = 0.22f) else Surface1,
        ),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) Blood else CardBorder,
        ),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = if (compact) 36.dp else 48.dp)
                .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 4.dp else 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(if (compact) 24.dp else 32.dp)
                    .clip(CircleShape)
                    .background(if (player.alive) Surface2 else Color(0xFF2B1D20)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${player.id + 1}",
                    color = if (player.alive) Gold else Muted,
                    fontSize = if (compact) 12.sp else 14.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
            Spacer(Modifier.width(if (compact) 8.dp else 10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    player.name,
                    color = if (dimmed || !player.alive) Muted else Color(0xFFEDE7F2),
                    fontSize = if (compact) 13.sp else 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val marks = buildList {
                    if (!player.alive) add(t(player.deathReasonKey ?: "out_mark"))
                    if (player.fouls > 0) add(t("fouls_mark", player.fouls))
                    if (player.speechSkipPending) add(t("foul_skip"))
                }
                if (marks.isNotEmpty()) {
                    Text(
                        marks.joinToString(" · "),
                        color = if (player.fouls >= 3 && player.alive) ErrorRed else Muted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (badge != null) {
                val badgeTextColor = when (badgeColor) {
                    Blood -> ErrorRed
                    RedTeam -> RedTeamLight
                    else -> badgeColor
                }
                Text(
                    badge,
                    color = badgeTextColor,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeColor.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            if (trailing != null) {
                Text(
                    trailing,
                    color = trailingColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            extra?.invoke()
        }
    }
}

@Composable
fun PlayerPicker(
    players: List<Player>,
    selectedId: Int?,
    modifier: Modifier = Modifier,
    badgeFor: @Composable (Player) -> Pair<String, Color>? = { null },
    onSelect: (Int) -> Unit,
) {
    LazyColumn(modifier.fillMaxSize()) {
        items(players, key = { it.id }) { p ->
            val badge = badgeFor(p)
            PlayerRow(
                player = p,
                selected = p.id == selectedId,
                badge = badge?.first,
                badgeColor = badge?.second ?: Gold,
                onClick = { onSelect(p.id) },
            )
        }
    }
}

/**
 * Сітка 2×5 із фіксованими позиціями місць 1..10: без скролу,
 * великі зони натискання і м'язова пам'ять у темряві та під таймер.
 */
@Composable
fun SeatPickerGrid(
    players: List<Player>,
    modifier: Modifier = Modifier,
    isSelected: (Player) -> Boolean = { false },
    isEnabled: (Player) -> Boolean = { true },
    tintFor: (Player) -> Color? = { null },
    badgeFor: @Composable (Player) -> Pair<String, Color>? = { null },
    accentColor: Color = Gold,
    onSelect: (Int) -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        players.chunked(2).forEach { pair ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pair.forEach { p ->
                    val selected = isSelected(p)
                    val enabled = isEnabled(p)
                    val customTint = tintFor(p)
                    val badge = badgeFor(p)
                    val bg = when {
                        selected -> accentColor.copy(alpha = 0.22f)
                        customTint != null -> customTint.copy(alpha = 0.22f)
                        !enabled -> Surface1.copy(alpha = 0.45f)
                        else -> Surface1
                    }
                    val borderColor = when {
                        selected -> accentColor
                        customTint != null -> customTint
                        !enabled -> CardBorder.copy(alpha = 0.4f)
                        else -> CardBorder
                    }
                    Row(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(bg)
                            .border(if (selected || customTint != null) 2.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
                            .clickable(enabled = enabled, role = SemanticsRole.Button) { onSelect(p.id) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        selected -> accentColor
                                        enabled -> Surface2
                                        else -> Color(0xFF231D27)
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${p.id + 1}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                color = when {
                                    selected -> Ink
                                    enabled -> Gold
                                    else -> Muted.copy(alpha = 0.55f)
                                },
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                p.name,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = when {
                                    selected -> Color(0xFFFFFFFF)
                                    enabled -> Color(0xFFEDE7F2)
                                    else -> Muted.copy(alpha = 0.55f)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (badge != null) {
                                val badgeTextColor = when (badge.second) {
                                    Blood -> ErrorRed
                                    RedTeam -> RedTeamLight
                                    else -> badge.second
                                }
                                Text(
                                    badge.first,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (enabled) badgeTextColor else badgeTextColor.copy(alpha = 0.55f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** Таймер із табличними цифрами (не «смикається» при відліку) та компактним режимом для ночі. */
@Composable
fun SpeechTimer(
    totalSeconds: Int,
    key: Any,
    autoStart: Boolean = false,
    compact: Boolean = false,
    soundEnabled: Boolean = true,
    onFinished: () -> Unit = {},
) {
    val music = LocalMusic.current
    var remaining by rememberSaveable(key) { mutableIntStateOf(totalSeconds) }
    var running by rememberSaveable(key) { mutableStateOf(autoStart) }
    var fired by rememberSaveable(key) { mutableStateOf(false) }

    LaunchedEffect(running, key) {
        val isShort = totalSeconds <= 15
        val halfway = if (totalSeconds >= 30) totalSeconds / 2 else -1
        var nextTickNanos = System.nanoTime() + 1_000_000_000L
        while (running && remaining > 0) {
            val waitMs = ((nextTickNanos - System.nanoTime()) / 1_000_000L).coerceAtLeast(0L)
            delay(waitMs)
            nextTickNanos += 1_000_000_000L
            remaining -= 1
            if (remaining == halfway && remaining > 10 && soundEnabled) {
                music.countdownHalfway()
            }
            when {
                remaining == 10 && !isShort -> {
                    if (soundEnabled) music.countdownTick(10)
                    music.vibrate(strong = false)
                }
                remaining == 9 && !isShort -> {
                    if (soundEnabled) music.countdownTick(9)
                }
                remaining in 1..8 -> {
                    if (soundEnabled) music.countdownTick(remaining)
                    if (isShort && totalSeconds > 5 && remaining == 5) {
                        music.vibrate(strong = false)
                    }
                }
            }
        }
        if (remaining == 0 && !fired) {
            fired = true
            running = false
            if (soundEnabled) music.countdownZero()
            music.vibrate(strong = true)
            onFinished()
        }
    }

    val progress = if (totalSeconds == 0) 0f else remaining / totalSeconds.toFloat()
    val warnAt = if (totalSeconds <= 15) 5 else 10
    val isLow = remaining <= warnAt
    val timeText = "%d:%02d".format(remaining / 60, remaining % 60)

    if (compact) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Surface1)
                .border(1.dp, if (isLow) ErrorRed.copy(alpha = 0.6f) else CardBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    timeText,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    color = if (isLow) ErrorRed else Color(0xFFEDE7F2),
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { running = !running },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (running) Surface2 else Gold,
                        contentColor = if (running) Color(0xFFEDE7F2) else Ink,
                    ),
                ) {
                    Icon(
                        if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (running) t("pause") else t("start"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = {
                        running = false
                        remaining = totalSeconds
                        fired = false
                    },
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = t("reset"), tint = Moon)
                }
            }
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = if (isLow) Blood else Gold,
                trackColor = Surface2,
            )
        }
        return
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Surface1)
            .border(1.dp, if (isLow) ErrorRed.copy(alpha = 0.65f) else CardBorder, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            timeText,
            fontSize = 56.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            color = if (isLow) ErrorRed else Color(0xFFEDE7F2),
        )
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = if (isLow) Blood else Gold,
            trackColor = Surface2,
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { running = !running },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (running) Surface2 else Gold,
                    contentColor = if (running) Color(0xFFEDE7F2) else Ink,
                ),
            ) {
                Icon(
                    if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = null,
                )
                Spacer(Modifier.width(6.dp))
                Text(if (running) t("pause") else t("start"), fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = {
                    running = false
                    remaining = totalSeconds
                    fired = false
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFF42394E)),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, tint = Moon)
                Spacer(Modifier.width(6.dp))
                Text(t("reset"), color = Color(0xFFEDE7F2))
            }
        }
    }
}

@Composable
fun MiniPlayer() {
    val music = LocalMusic.current
    var showVolume by remember { mutableStateOf(false) }
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Surface1)
                .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { music.enableMusic(!music.enabled) }) {
                Icon(
                    if (music.enabled) Icons.Filled.MusicNote else Icons.Filled.MusicOff,
                    contentDescription = if (music.enabled) t("music_toggle_off") else t("music_toggle_on"),
                    tint = if (music.enabled) Gold else Muted,
                )
            }
            Text(
                if (music.enabled) music.currentTitle.ifBlank { t("music") } else t("music_off"),
                color = Muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .selectable(selected = false, role = SemanticsRole.Button) { showVolume = !showVolume },
                textAlign = TextAlign.Center,
            )
            IconButton(onClick = { music.toggle() }, enabled = music.enabled) {
                Icon(
                    if (music.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (music.isPlaying) t("pause") else t("play_music"),
                    tint = if (music.enabled) Moon else Muted,
                )
            }
            IconButton(onClick = { music.next() }, enabled = music.enabled) {
                Icon(
                    Icons.Filled.SkipNext,
                    contentDescription = t("next_track"),
                    tint = if (music.enabled) Moon else Muted,
                )
            }
        }
        if (showVolume) {
            Slider(
                value = music.volume,
                onValueChange = { music.changeVolume(it) },
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
}

@Suppress("unused")
val systemBarsInsets: WindowInsets
    @Composable get() = WindowInsets.systemBars
