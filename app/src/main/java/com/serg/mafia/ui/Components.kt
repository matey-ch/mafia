package com.serg.mafia.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serg.mafia.audio.MusicController
import com.serg.mafia.model.Player
import com.serg.mafia.model.Role
import kotlinx.coroutines.delay

val LocalMusic = staticCompositionLocalOf<MusicController> { error("music controller is not provided") }
val LocalHeaderActions = staticCompositionLocalOf<@Composable () -> Unit> { {} }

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
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color(0xFFEDE7F2),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            headerActions()
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.weight(1f)) { content() }
        if (bottom != null) {
            Spacer(Modifier.height(8.dp))
            bottom()
        }
        MiniPlayer()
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
            .heightIn(min = 54.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
    ) {
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, textAlign = TextAlign.Center)
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
    ) {
        // На телефоне кнопки в ряду узкие: текст ужимаем до двух строк.
        Text(
            text,
            color = Muted,
            fontSize = 14.sp,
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
                .border(2.dp, factionColor(role.faction).copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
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

/** Строка игрока в списке: номер, имя, метки фолов/ролей, отметка выбора. */
@Composable
fun PlayerRow(
    player: Player,
    selected: Boolean = false,
    trailing: String? = null,
    trailingColor: Color = Muted,
    badge: String? = null,
    badgeColor: Color = Gold,
    dimmed: Boolean = false,
    onClick: (() -> Unit)? = null,
    extra: @Composable (() -> Unit)? = null,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .then(
                if (onClick != null)
                    Modifier.selectable(selected = selected, role = SemanticsRole.RadioButton) { onClick() }
                else
                    Modifier
            ),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) Blood.copy(alpha = 0.22f) else Surface1,
        ),
        border = if (selected) androidx.compose.foundation.BorderStroke(1.5.dp, Blood) else null,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (player.alive) Surface2 else Color(0xFF2A1D1D)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${player.id + 1}",
                    color = if (player.alive) Gold else Muted,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    player.name,
                    color = if (dimmed || !player.alive) Muted else Color(0xFFEDE7F2),
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val marks = buildList {
                    if (!player.alive) add(t(player.deathReasonKey ?: "out_mark"))
                    if (player.fouls > 0) add(t("fouls_mark", player.fouls))
                    if (player.speechSkipPending) add(t("skip_speech_mark"))
                }
                if (marks.isNotEmpty()) {
                    Text(
                        marks.joinToString(" · "),
                        color = Muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (badge != null) {
                // Текстовий колір бейджа: Blood і RedTeam занадто темні для тексту на 14% тлі.
                val badgeTextColor = when (badgeColor) {
                    Blood -> ErrorRed
                    RedTeam -> RedTeamLight
                    else -> badgeColor
                }
                Text(
                    badge,
                    color = badgeTextColor,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeColor.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            if (trailing != null) {
                Text(
                    trailing,
                    color = trailingColor,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            extra?.invoke()
        }
    }
}

/** Список для выбора цели: живые сверху, мёртвые не показываем. */
@Composable
fun PlayerPicker(
    players: List<Player>,
    selectedId: Int?,
    modifier: Modifier = Modifier,
    // @Composable: подписи бейджей берутся из словаря переводов.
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
 * Таймер речи: старт / пауза / сброс. Сам не тикает в фоне —
 * ведущий держит телефон в руках и экран не гаснет.
 */
@Composable
fun SpeechTimer(
    totalSeconds: Int,
    key: Any,
    autoStart: Boolean = false,
    compact: Boolean = false,
    onFinished: () -> Unit = {},
) {
    var remaining by rememberSaveable(key) { mutableIntStateOf(totalSeconds) }
    var running by rememberSaveable(key) { mutableStateOf(autoStart) }
    var fired by rememberSaveable(key) { mutableStateOf(false) }

    LaunchedEffect(running, key) {
        while (running && remaining > 0) {
            delay(1000)
            remaining -= 1
        }
        if (remaining == 0 && !fired) {
            fired = true
            running = false
            onFinished()
        }
    }

    val progress = if (totalSeconds == 0) 0f else remaining / totalSeconds.toFloat()
    val warnAt = if (totalSeconds <= 15) 3 else 10
    val isLow = remaining <= warnAt

    if (compact) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Surface1)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "%d:%02d".format(remaining / 60, remaining % 60),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isLow) ErrorRed else Color(0xFFEDE7F2),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { running = !running }) {
                    Icon(
                        if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (running) t("pause") else t("start"),
                        tint = Gold,
                    )
                }
                IconButton(
                    onClick = {
                        running = false
                        remaining = totalSeconds
                        fired = false
                    },
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = t("reset"),
                        tint = Moon,
                    )
                }
            }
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

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(
            "%d:%02d".format(remaining / 60, remaining % 60),
            fontSize = 56.sp,
            fontWeight = FontWeight.Bold,
            color = if (isLow) ErrorRed else Color(0xFFEDE7F2),
        )
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = if (isLow) Blood else Gold,
            trackColor = Surface2,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { running = !running },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Surface2),
            ) {
                // Icon всередині кнопки з текстом — contentDescription=null (текст є підписом)
                Icon(
                    if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Gold,
                )
                Spacer(Modifier.width(6.dp))
                Text(if (running) t("pause") else t("start"), color = Color(0xFFEDE7F2))
            }
            Button(
                onClick = {
                    running = false
                    remaining = totalSeconds
                    fired = false
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Surface2),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, tint = Moon)
                Spacer(Modifier.width(6.dp))
                Text(t("reset"), color = Color(0xFFEDE7F2))
            }
        }
    }
}

/** Мини-плеер: живёт внизу каждого экрана. */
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
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Описуємо дію («Вимкнути/Увімкнути музику»), а не поточний стан іконки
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
