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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import com.serg.mafia.audio.MusicController
import com.serg.mafia.audio.Sfx
import com.serg.mafia.audio.Track
import com.serg.mafia.crash.CrashReporter
import com.serg.mafia.data.PrefsMafiaStore
import com.serg.mafia.model.GameViewModel
import com.serg.mafia.model.Phase
import com.serg.mafia.ui.BestMoveScreen
import com.serg.mafia.ui.CheatSheetDialog
import com.serg.mafia.ui.DealScreen
import com.serg.mafia.ui.EmptySpeechScreen
import com.serg.mafia.ui.ErrorRed
import com.serg.mafia.ui.FoulDialog
import com.serg.mafia.ui.GameOverScreen
import com.serg.mafia.ui.Gold
import com.serg.mafia.ui.IntroNightScreen
import com.serg.mafia.ui.Lang
import com.serg.mafia.ui.LastSpeechScreen
import com.serg.mafia.ui.LocalHeaderActions
import com.serg.mafia.ui.LocalLang
import com.serg.mafia.ui.LocalMusic
import com.serg.mafia.ui.MafiaTheme
import com.serg.mafia.ui.MorningScreen
import com.serg.mafia.ui.Muted
import com.serg.mafia.ui.MusicSettingsDialog
import com.serg.mafia.ui.TimersDialog
import com.serg.mafia.ui.NightScreen
import com.serg.mafia.ui.RaiseVoteScreen
import com.serg.mafia.ui.RevoteSpeechScreen
import com.serg.mafia.ui.SetupScreen
import com.serg.mafia.ui.SpeechScreen
import com.serg.mafia.ui.Surface1
import com.serg.mafia.ui.VoteScreen
import com.serg.mafia.ui.rawString
import com.serg.mafia.ui.t
import com.serg.mafia.ui.tr

class MainActivity : ComponentActivity() {

    private val vm: GameViewModel by viewModels()
    private lateinit var music: MusicController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReporter.init(this)
        vm.attachStore(PrefsMafiaStore(this))
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        music = MusicController(this)

        val prefs = getSharedPreferences("mafia", Context.MODE_PRIVATE)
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
    val SECURE_PHASES = setOf(Phase.DEAL, Phase.FIRST_NIGHT, Phase.NIGHT)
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
    var timersOpen by remember { mutableStateOf(false) }
    var exitOpen by remember { mutableStateOf(false) }
    var lastSfxKey by rememberSaveable { mutableStateOf<String?>(null) }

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

    BackHandler(enabled = s.phase != Phase.SETUP || cheatOpen || foulOpen || musicOpen || timersOpen || exitOpen) {
        when {
            cheatOpen -> cheatOpen = false
            foulOpen -> foulOpen = false
            musicOpen -> musicOpen = false
            timersOpen -> timersOpen = false
            exitOpen -> exitOpen = false
            s.phase == Phase.DEAL && s.dealIndex > 0 -> vm.dealBack()
            s.phase == Phase.FIRST_NIGHT && s.firstNightStepIndex > 0 -> vm.firstNightBack()
            s.phase == Phase.DAY -> vm.speechBack()
            s.phase == Phase.VOTE -> vm.voteBack()
            s.phase == Phase.REVOTE_SPEECH -> vm.revoteBack()
            s.phase == Phase.RAISE_VOTE -> vm.raiseVoteBack()
            s.phase == Phase.NIGHT -> vm.nightBack()
            s.phase == Phase.BEST_MOVE -> vm.bestMoveBack()
            s.phase == Phase.MORNING -> vm.morningBack()
            s.phase == Phase.LAST_SPEECH -> vm.lastSpeechBack()
            s.phase == Phase.GAME_OVER && s.lastSpeechQueue.isNotEmpty() -> vm.gameOverBack()
            s.phase != Phase.SETUP -> exitOpen = true
        }
    }

    LaunchedEffect(s.phase, s.nightNumber, s.dayNumber) {
        val sfxKey = "${s.phase}_${s.nightNumber}_${s.dayNumber}"
        val playSfx = lastSfxKey != sfxKey
        if (playSfx) lastSfxKey = sfxKey
        when (s.phase) {
            Phase.SETUP -> music.stop()
            Phase.DEAL -> music.play(Track.NIGHT)
            Phase.FIRST_NIGHT, Phase.NIGHT, Phase.BEST_MOVE -> {
                music.play(Track.NIGHT)
                if (playSfx && s.phase != Phase.BEST_MOVE) music.sfx(Sfx.GONG)
            }
            Phase.MORNING -> {
                music.play(Track.DAY)
                if (playSfx) {
                    if (s.lastNight.killedId == null) music.sfx(Sfx.MORNING) else music.sfx(Sfx.SHOT)
                }
            }
            Phase.DAY, Phase.LAST_SPEECH, Phase.GAME_OVER -> music.play(Track.DAY)
            Phase.VOTE, Phase.REVOTE_SPEECH, Phase.RAISE_VOTE -> music.play(Track.VOTE)
        }
    }

    val fouledCount = s.players.count { it.alive && it.fouls > 0 }
    val hasThreeFouls = s.players.any { it.alive && it.fouls >= 3 }

    val headerActions: @Composable () -> Unit = {
        Row {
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
                    tint = if (hasThreeFouls) ErrorRed else Gold,
                    badgeCount = fouledCount,
                )
                HeaderIconButton(
                    onClick = { cheatOpen = true },
                    icon = Icons.AutoMirrored.Filled.List,
                    text = t("cheatsheet"),
                )
                HeaderIconButton(
                    onClick = { timersOpen = true },
                    icon = Icons.Filled.Timer,
                    text = t("timers_btn"),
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
                Phase.SETUP -> SetupScreen(vm)
                Phase.DEAL -> DealScreen(vm)
                Phase.FIRST_NIGHT -> IntroNightScreen(vm)
                Phase.DAY -> if (s.speakerId != null) SpeechScreen(vm) else EmptySpeechScreen(vm)
                Phase.VOTE -> VoteScreen(vm)
                Phase.REVOTE_SPEECH -> RevoteSpeechScreen(vm)
                Phase.RAISE_VOTE -> RaiseVoteScreen(vm)
                Phase.NIGHT -> NightScreen(vm)
                Phase.BEST_MOVE -> BestMoveScreen(vm)
                Phase.MORNING -> MorningScreen(vm)
                Phase.LAST_SPEECH -> LastSpeechScreen(vm)
                Phase.GAME_OVER -> GameOverScreen(vm)
            }
        }
    }

    if (foulOpen) FoulDialog(vm) { foulOpen = false }
    if (cheatOpen) CheatSheetDialog(vm) { cheatOpen = false }
    if (timersOpen) TimersDialog(vm) { timersOpen = false }
    if (musicOpen) MusicSettingsDialog(vm) { musicOpen = false }
    if (exitOpen) {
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
    icon: ImageVector,
    text: String,
    tint: Color = Gold,
    badgeCount: Int = 0,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(text) } },
        state = rememberTooltipState(),
    ) {
        IconButton(onClick = onClick) {
            Box {
                Icon(icon, contentDescription = text, tint = tint)
                if (badgeCount > 0) {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .align(androidx.compose.ui.Alignment.TopEnd)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(com.serg.mafia.ui.Blood),
                    ) {
                        Text(
                            "$badgeCount",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }
        }
    }
}
