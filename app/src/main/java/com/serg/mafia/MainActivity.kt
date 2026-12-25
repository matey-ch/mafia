package com.serg.mafia

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.serg.mafia.audio.MusicController
import com.serg.mafia.audio.Sfx
import com.serg.mafia.audio.Track
import com.serg.mafia.crash.CrashReporter
import com.serg.mafia.model.GameViewModel
import com.serg.mafia.model.Phase
import com.serg.mafia.ui.CheatSheetDialog
import com.serg.mafia.ui.DealScreen
import com.serg.mafia.ui.EmptySpeechScreen
import com.serg.mafia.ui.FoulDialog
import com.serg.mafia.ui.GameOverScreen
import androidx.compose.ui.graphics.Color
import com.serg.mafia.ui.ErrorRed
import com.serg.mafia.ui.Gold
import com.serg.mafia.ui.Lang
import com.serg.mafia.ui.LastSpeechScreen
import com.serg.mafia.ui.LocalHeaderActions
import com.serg.mafia.ui.LocalLang
import com.serg.mafia.ui.IntroNightScreen
import com.serg.mafia.ui.LocalMusic
import com.serg.mafia.ui.MafiaTheme
import com.serg.mafia.ui.MorningScreen
import com.serg.mafia.ui.Muted
import com.serg.mafia.ui.MusicSettingsDialog
import com.serg.mafia.ui.NightScreen
import com.serg.mafia.ui.SetupScreen
import com.serg.mafia.ui.SpeechScreen
import com.serg.mafia.ui.rawString
import com.serg.mafia.ui.t
import com.serg.mafia.ui.tr
import com.serg.mafia.ui.Surface1
import com.serg.mafia.ui.VoteScreen

class MainActivity : ComponentActivity() {

    private val vm: GameViewModel by viewModels()
    private lateinit var music: MusicController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReporter.init(this)
        // Тема всегда тёмная: auto() по системной теме дал бы тёмные значки на тёмном фоне.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        // Партия идёт с телефоном в руках у ведущего — гасить экран нельзя.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        music = MusicController(this)

        val prefs = getSharedPreferences("mafia", Context.MODE_PRIVATE)
        // Язык интерфейса переживает перезапуск: по умолчанию украинский.
        val saved = Lang.of(prefs.getString("lang", vm.s.setup.lang))
        applyLang(saved)

        setContent {
            val lang = Lang.of(vm.s.setup.lang)
            music.builtinTitle = { track -> tr(lang, "music_builtin", tr(lang, track.titleKey)) }
            MafiaTheme {
                CompositionLocalProvider(LocalMusic provides music, LocalLang provides lang) {
                    Root(vm) { chosen ->
                        prefs.edit().putString("lang", chosen.code).apply()
                        applyLang(chosen)
                    }
                }
            }
        }
    }

    /** Смена языка меняет и шаблон имён по умолчанию («Гравець 1» / «Игрок 1» / «Player 1»). */
    private fun applyLang(lang: Lang) {
        vm.setLang(lang.code, rawString(lang, "player_n"))
    }

    override fun onStop() {
        super.onStop()
        music.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        music.stop()
    }
}

object SecurityUtils {
    val SECURE_PHASES = setOf(Phase.DEAL, Phase.INTRO_NIGHT, Phase.NIGHT)
    fun isSecureScreen(phase: Phase, cheatOpen: Boolean): Boolean =
        phase in SECURE_PHASES || cheatOpen
}

@Composable
private fun Root(vm: GameViewModel, onLangChange: (Lang) -> Unit) {
    val music = LocalMusic.current
    val s = vm.s
    var cheatOpen by remember { mutableStateOf(false) }
    var foulOpen by remember { mutableStateOf(false) }
    var musicOpen by remember { mutableStateOf(false) }
    var exitOpen by remember { mutableStateOf(false) }
    var lastSfxKey by rememberSaveable { mutableStateOf<String?>(null) }

    // Защита от скриншотов и превью в Недавних на экранах с тайными ролями (В16)
    val context = LocalContext.current
    val window = (context as? Activity)?.window
    val requiresSecure = SecurityUtils.isSecureScreen(s.phase, cheatOpen)
    DisposableEffect(requiresSecure) {
        if (requiresSecure) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    // Обработка кнопки Назад: возврат на шаг назад в фазах или подтверждение выхода из партии
    BackHandler(enabled = s.phase != Phase.SETUP || cheatOpen || foulOpen || musicOpen || exitOpen) {
        when {
            cheatOpen -> cheatOpen = false
            foulOpen -> foulOpen = false
            musicOpen -> musicOpen = false
            exitOpen -> exitOpen = false
            s.phase == Phase.DEAL && s.dealIndex > 0 -> vm.dealBack()
            s.phase == Phase.INTRO_NIGHT && s.introStepIndex > 0 -> vm.introBack()
            s.phase == Phase.INTRO_DAY -> vm.speechBack()
            s.phase == Phase.NIGHT -> vm.nightBack()
            s.phase == Phase.MORNING -> vm.morningBack()
            s.phase == Phase.DAY -> vm.speechBack()
            s.phase == Phase.VOTE -> vm.voteBack()
            s.phase == Phase.LAST_SPEECH -> vm.lastSpeechBack()
            s.phase == Phase.GAME_OVER && s.lastSpeechQueue.isNotEmpty() -> vm.gameOverBack()
            s.phase != Phase.SETUP -> exitOpen = true
        }
    }

    // Музыка и сигналы едут за фазой партии.
    LaunchedEffect(s.phase, s.nightNumber, s.dayNumber) {
        val sfxKey = "${s.phase}_${s.nightNumber}_${s.dayNumber}"
        val playSfx = lastSfxKey != sfxKey
        if (playSfx) {
            lastSfxKey = sfxKey
        }
        when (s.phase) {
            Phase.SETUP -> music.stop()
            Phase.DEAL -> music.play(Track.NIGHT)
            Phase.INTRO_NIGHT -> {
                music.play(Track.NIGHT)
                if (playSfx) music.sfx(Sfx.GONG)
            }
            Phase.NIGHT -> {
                music.play(Track.NIGHT)
                if (playSfx) music.sfx(Sfx.GONG)
            }
            Phase.MORNING -> {
                music.play(Track.DAY)
                if (playSfx) {
                    if (s.lastNight.killed.isEmpty()) music.sfx(Sfx.MORNING) else music.sfx(Sfx.SHOT)
                }
            }
            Phase.INTRO_DAY, Phase.DAY, Phase.LAST_SPEECH -> music.play(Track.DAY)
            Phase.VOTE -> music.play(Track.VOTE)
            Phase.GAME_OVER -> music.play(Track.DAY)
        }
    }

    val headerActions: @Composable () -> Unit = {
        // Быстрый доступ ведущего: домой / фолы / шпаргалка / музыка.
        androidx.compose.foundation.layout.Row {
            if (s.phase != Phase.SETUP) {
                HeaderIconButton(
                    onClick = { exitOpen = true },
                    icon = Icons.Filled.Home,
                    text = t("to_setup"),
                )
            }
            if (s.phase != Phase.SETUP && s.phase != Phase.DEAL) {
                HeaderIconButton(
                    onClick = { foulOpen = true },
                    icon = Icons.Filled.Flag,
                    text = t("fouls_title"),
                )
                HeaderIconButton(
                    onClick = { cheatOpen = true },
                    icon = Icons.Filled.List,
                    text = t("cheatsheet"),
                )
            }
            HeaderIconButton(
                onClick = { musicOpen = true },
                icon = Icons.Filled.MusicNote,
                text = t("music"),
            )
        }
    }

    CompositionLocalProvider(LocalHeaderActions provides headerActions) {
        Box(Modifier.fillMaxSize()) {
            when (s.phase) {
                Phase.SETUP -> SetupScreen(vm, onLangChange)
                Phase.DEAL -> DealScreen(vm)
                Phase.INTRO_NIGHT -> IntroNightScreen(vm)
                Phase.INTRO_DAY -> if (s.speakerId != null) SpeechScreen(vm, intro = true) else EmptySpeechScreen(vm)
                Phase.NIGHT -> NightScreen(vm)
                Phase.MORNING -> MorningScreen(vm)
                Phase.DAY -> if (s.speakerId != null) SpeechScreen(vm, intro = false) else EmptySpeechScreen(vm)
                Phase.VOTE -> VoteScreen(vm)
                Phase.LAST_SPEECH -> LastSpeechScreen(vm)
                Phase.GAME_OVER -> GameOverScreen(vm)
            }
        }
    }

    if (foulOpen) FoulDialog(vm) { foulOpen = false }
    if (cheatOpen) CheatSheetDialog(vm) { cheatOpen = false }
    if (musicOpen) MusicSettingsDialog { musicOpen = false }
    if (exitOpen) {
        // Нажал «старт» случайно — из партии всегда можно выйти обратно к столу.
        AlertDialog(
            onDismissRequest = { exitOpen = false },
            containerColor = Surface1,
            title = { Text(t("exit_title"), color = Color(0xFFEDE7F2)) },
            text = { Text(t("exit_body"), color = Muted) },
            confirmButton = {
                TextButton(onClick = {
                    vm.backToSetup()
                    exitOpen = false
                }) { Text(t("exit_yes"), color = ErrorRed) }
            },
            dismissButton = {
                TextButton(onClick = { exitOpen = false }) { Text(t("exit_no"), color = Gold) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HeaderIconButton(
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(text) } },
        state = rememberTooltipState(),
    ) {
        IconButton(onClick = onClick) {
            Icon(icon, contentDescription = text, tint = Gold)
        }
    }
}
