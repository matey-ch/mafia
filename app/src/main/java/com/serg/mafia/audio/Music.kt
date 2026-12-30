package com.serg.mafia.audio

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.serg.mafia.R
import com.serg.mafia.crash.CrashReporter
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/** Фоновая дорожка под фазу партии. */
enum class Track(val titleKey: String, val resId: Int, val prefKey: String) {
    NIGHT("track_night", R.raw.music_night, "night"),
    DAY("track_day", R.raw.music_day, "day"),
    VOTE("track_vote", R.raw.music_vote, "vote"),
}

/** Что звучит в фазе: тишина, встроенный трек или выбранные из библиотеки. */
enum class PhaseMode { SILENCE, BUILTIN, LIBRARY }

/** Трек из библиотеки ведущего: файл на телефоне и его читаемое имя. */
data class LibraryTrack(val uri: String, val name: String)

/** Короткие сигналы ведущего. */
enum class Sfx(val resId: Int) {
    GONG(R.raw.sfx_gong),
    MORNING(R.raw.sfx_morning),
    SHOT(R.raw.sfx_shot),
    TIMEUP(R.raw.sfx_timeup),
}

/**
 * Плеер на голом MediaPlayer: медиа-сессия и foreground-service не нужны — экран во
 * время партии не гаснет, а вес приложения важнее (см. грабли в spec.mafia).
 *
 * Музыка устроена как библиотека + назначение: ведущий один раз добавляет файлы или
 * целую папку, а потом на каждую фазу выбирает треки из готового списка. По умолчанию
 * звучит только ночь — днём и на голосовании музыка мешает разговору за столом.
 */
class MusicController(context: Context) {

    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("mafia_music", Context.MODE_PRIVATE)

    private var player: MediaPlayer? = null
    private var sfxPlayer: MediaPlayer? = null

    var currentTrack by mutableStateOf<Track?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var enabled by mutableStateOf(prefs.getBoolean("enabled", true))
        private set
    var volume by mutableFloatStateOf(prefs.getFloat("volume", 0.6f))
        private set
    var currentTitle by mutableStateOf("")
        private set
    private var settingsVersion by mutableIntStateOf(0)

    /** Библиотека ведущего — общий список, из которого музыка назначается фазам. */
    val library = mutableStateListOf<LibraryTrack>()

    /** Как подписать встроенный трек в мини-плеере — подставляет UI на языке интерфейса. */
    var builtinTitle: (Track) -> String = { it.name }

    init {
        library.addAll(loadLibrary())
    }

    // ── библиотека ───────────────────────────────────────────────────────────
    private fun loadLibrary(): List<LibraryTrack> =
        prefs.getString("library", "")!!
            .split("\n")
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split(SEP)
                if (parts.size == 2) LibraryTrack(parts[0], parts[1]) else null
            }

    private fun saveLibrary() {
        prefs.edit()
            .putString("library", library.joinToString("\n") { it.uri + SEP + it.name })
            .apply()
    }

    private fun displayName(uri: Uri): String {
        val fromResolver = runCatching {
            app.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            }
        }.onFailure { CrashReporter.recordException(it) }.getOrNull()
        return (fromResolver ?: uri.lastPathSegment ?: "track").substringAfterLast('/')
    }

    private fun persist(uri: Uri) {
        runCatching {
            app.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }.onFailure { CrashReporter.recordException(it) }
    }

    /** Добавить отдельные файлы, выбранные системным диалогом. */
    fun addFiles(uris: List<Uri>) {
        uris.forEach { uri ->
            persist(uri)
            val item = LibraryTrack(uri.toString(), displayName(uri))
            if (library.none { it.uri == item.uri }) library += item
        }
        saveLibrary()
    }

    /** Добавить всю папку разом: из неё забираются аудиофайлы. */
    fun addFolder(treeUri: Uri) {
        persist(treeUri)
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }
            .onFailure { CrashReporter.recordException(it) }
            .getOrNull() ?: return
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
        runCatching {
            app.contentResolver.query(
                children,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                ),
                null,
                null,
                null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0)
                    val name = c.getString(1) ?: id
                    val mime = c.getString(2) ?: ""
                    val isAudio = mime.startsWith("audio/") ||
                        name.substringAfterLast('.', "").lowercase() in AUDIO_EXT
                    if (!isAudio) continue
                    val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id).toString()
                    if (library.none { it.uri == uri }) library += LibraryTrack(uri, name)
                }
            }
        }.onFailure { CrashReporter.recordException(it) }
        saveLibrary()
    }

    fun removeFromLibrary(track: LibraryTrack) {
        library.remove(track)
        Track.entries.forEach { phase ->
            val next = selection(phase).filter { it != track.uri }
            saveSelection(phase, next)
            if (next.isEmpty() && mode(phase) == PhaseMode.LIBRARY) {
                prefs.edit().putString("mode_${phase.prefKey}", PhaseMode.SILENCE.name).apply()
            }
        }
        settingsVersion += 1
        saveLibrary()
        currentTrack?.let { play(it, restart = true) }
    }

    fun clearLibrary() {
        library.clear()
        Track.entries.forEach { phase ->
            saveSelection(phase, emptyList())
            if (mode(phase) == PhaseMode.LIBRARY) {
                prefs.edit().putString("mode_${phase.prefKey}", PhaseMode.SILENCE.name).apply()
            }
        }
        settingsVersion += 1
        saveLibrary()
        stop()
    }

    // ── назначение музыки фазам ──────────────────────────────────────────────
    /** По умолчанию звучит только ночь: день и голосование идут в тишине. */
    private fun defaultMode(track: Track) =
        if (track == Track.NIGHT) PhaseMode.BUILTIN else PhaseMode.SILENCE

    fun mode(track: Track): PhaseMode {
        settingsVersion // читаємо лічильник, щоб Compose перемальовував вибір миттєво
        return runCatching {
            PhaseMode.valueOf(prefs.getString("mode_${track.prefKey}", null) ?: defaultMode(track).name)
        }.onFailure { CrashReporter.recordException(it) }.getOrDefault(defaultMode(track))
    }

    fun setMode(track: Track, mode: PhaseMode) {
        prefs.edit().putString("mode_${track.prefKey}", mode.name).apply()
        settingsVersion += 1
        if (currentTrack == track) play(track, restart = true)
    }

    fun selection(track: Track): List<String> {
        settingsVersion // читаємо лічильник для реактивного оновлення списку обраних треків
        return prefs.getString("sel_${track.prefKey}", "")!!.split("\n").filter { it.isNotBlank() }
    }

    private fun saveSelection(track: Track, uris: List<String>) {
        prefs.edit().putString("sel_${track.prefKey}", uris.joinToString("\n")).apply()
        settingsVersion += 1
    }

    /** Отметить или снять трек библиотеки для фазы. Первый выбор включает режим «свои». */
    fun toggleForPhase(track: Track, uri: String) {
        val cur = selection(track).toMutableList()
        if (!cur.remove(uri)) cur += uri
        saveSelection(track, cur)
        when {
            cur.isNotEmpty() -> setMode(track, PhaseMode.LIBRARY)
            mode(track) == PhaseMode.LIBRARY -> setMode(track, PhaseMode.SILENCE)
            currentTrack == track -> play(track, restart = true)
        }
    }

    fun phaseTracks(track: Track): List<LibraryTrack> =
        selection(track).mapNotNull { uri -> library.firstOrNull { it.uri == uri } }

    // ── воспроизведение ──────────────────────────────────────────────────────
    private var indexInTrack = 0

    fun play(track: Track, restart: Boolean = false) {
        val sameTrack = currentTrack == track
        currentTrack = track
        if (!enabled || mode(track) == PhaseMode.SILENCE) {
            release()
            isPlaying = false
            currentTitle = ""
            return
        }
        if (!restart && sameTrack && player != null && isPlaying) return
        indexInTrack = 0
        startCurrent()
    }

    private fun startCurrent() {
        val track = currentTrack ?: return
        release()
        val chosen = if (mode(track) == PhaseMode.LIBRARY) phaseTracks(track) else emptyList()
        val mp = if (chosen.isEmpty()) {
            currentTitle = builtinTitle(track)
            MediaPlayer.create(app, track.resId)?.apply { isLooping = true }
        } else {
            val item = chosen[indexInTrack % chosen.size]
            currentTitle = item.name
            runCatching {
                MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    setDataSource(app, Uri.parse(item.uri))
                    isLooping = chosen.size == 1
                    prepare()
                }
            }.onFailure { CrashReporter.recordException(it) }.getOrNull()
        } ?: run {
            // Битый или отозванный URI — не роняем партию, откатываемся на встроенный.
            currentTitle = builtinTitle(track)
            MediaPlayer.create(app, track.resId)?.apply { isLooping = true }
        }
        player = mp ?: return
        mp.setVolume(volume, volume)
        mp.setOnCompletionListener { next() }
        mp.start()
        isPlaying = true
    }

    fun next() {
        val track = currentTrack ?: return
        val chosen = if (mode(track) == PhaseMode.LIBRARY) phaseTracks(track) else emptyList()
        if (chosen.isEmpty()) {
            player?.seekTo(0)
            player?.start()
            isPlaying = player != null
        } else {
            indexInTrack = (indexInTrack + 1) % chosen.size
            startCurrent()
        }
    }

    fun pause() {
        runCatching { player?.pause() }
        isPlaying = false
    }

    fun resume() {
        if (!enabled) return
        val track = currentTrack ?: return
        if (mode(track) == PhaseMode.SILENCE) return
        if (player == null) startCurrent() else runCatching { player?.start() }
        isPlaying = player != null
    }

    fun toggle() = if (isPlaying) pause() else resume()

    fun enableMusic(value: Boolean) {
        enabled = value
        prefs.edit().putBoolean("enabled", value).apply()
        if (!value) {
            release()
            isPlaying = false
        } else {
            currentTrack?.let { play(it, restart = true) }
        }
    }

    fun changeVolume(v: Float) {
        volume = v.coerceIn(0f, 1f)
        prefs.edit().putFloat("volume", volume).apply()
        runCatching { player?.setVolume(volume, volume) }
    }

    fun sfx(sound: Sfx) {
        if (!enabled) return
        runCatching { sfxPlayer?.release() }
        sfxPlayer = MediaPlayer.create(app, sound.resId)?.apply {
            setVolume(1f, 1f)
            setOnCompletionListener { it.release(); if (sfxPlayer === it) sfxPlayer = null }
            start()
        }
    }

    private val audioPool = Executors.newCachedThreadPool { r ->
        Thread(r, "mafia-audio").apply { isDaemon = true }
    }
    private val pcmCache = HashMap<Int, ShortArray>()

    /**
     * Сигнали таймера (Варіант 3):
     * - 10 с (лише якщо таймер ≥ 20 с): легкий дзвіночок E6 (1318.51 Гц)
     * - 0 с: яскравий латунний гонг E4 (329.63 Гц)
     */
    fun countdownWarning() {
        audioPool.execute {
            runCatching {
                val pcm = synchronized(pcmCache) {
                    pcmCache.getOrPut(WARNING_CACHE_KEY) { buildWarningBellPcm() }
                }
                playPcm(pcm)
            }.onFailure { CrashReporter.recordException(it) }
        }
    }

    /** Гучний яскравий латунний гонг на 0 секунд (E4, 329.63 Гц), накладається поверх музики. */
    fun countdownZero() {
        audioPool.execute {
            runCatching {
                val pcm = synchronized(pcmCache) {
                    pcmCache.getOrPut(GONG_CACHE_KEY) { buildBrassGongPcm() }
                }
                playPcm(pcm)
            }.onFailure { CrashReporter.recordException(it) }
        }
    }

    /** Сильна вібрація рівня будильника: короткий різкий імпульс на 10 с і подвійний на 0 с. */
    fun vibrate(strong: Boolean) {
        audioPool.execute {
            runCatching {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    app.getSystemService(VibratorManager::class.java)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                } ?: return@runCatching
                if (!vibrator.hasVibrator()) return@runCatching

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val hasAmp = vibrator.hasAmplitudeControl()
                    val effect = if (strong) {
                        val timings = longArrayOf(0L, 220L, 80L, 340L)
                        if (hasAmp) {
                            VibrationEffect.createWaveform(timings, intArrayOf(0, 255, 0, 255), -1)
                        } else {
                            VibrationEffect.createWaveform(timings, -1)
                        }
                    } else {
                        val amp = if (hasAmp) 255 else VibrationEffect.DEFAULT_AMPLITUDE
                        VibrationEffect.createOneShot(180L, amp)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val attrs = VibrationAttributes.Builder()
                            .setUsage(VibrationAttributes.USAGE_ALARM)
                            .build()
                        vibrator.vibrate(effect, attrs)
                    } else {
                        @Suppress("DEPRECATION")
                        val attrs = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                        @Suppress("DEPRECATION")
                        vibrator.vibrate(effect, attrs)
                    }
                } else {
                    @Suppress("DEPRECATION")
                    if (strong) {
                        vibrator.vibrate(longArrayOf(0L, 220L, 80L, 340L), -1)
                    } else {
                        vibrator.vibrate(180L)
                    }
                }
            }.onFailure { CrashReporter.recordException(it) }
        }
    }

    private fun playPcm(pcm: ShortArray) {
        val durationMs = (pcm.size * 1000L) / SAMPLE_RATE
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep(durationMs + 80L)
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    /** Легкий дзвіночок попередження на 10 с (E6 = 1318.51 Гц) з gong_preview.html. */
    private fun buildWarningBellPcm(): ShortArray {
        val buf = DoubleArray((SAMPLE_RATE * 1.00).toInt())
        addMalletStrike(buf, freqHz = 3200.0, q = 2.5, durSec = 0.018, gain = 0.28)
        val baseFreq = 1318.51
        val ratios = doubleArrayOf(1.0, 2.0, 2.756)
        val amps = doubleArrayOf(1.0, 0.42, 0.24)
        val durs = doubleArrayOf(0.95, 0.65, 0.45)
        val decayConst = ln(10000.0)
        val attackSec = 0.003

        for (p in ratios.indices) {
            val f = baseFreq * ratios[p]
            val amp = amps[p]
            val d = durs[p]
            val count = (d * SAMPLE_RATE).toInt().coerceAtMost(buf.size)
            for (i in 0 until count) {
                val t = i.toDouble() / SAMPLE_RATE
                val attack = if (t < attackSec) t / attackSec else 1.0
                buf[i] += sin(2.0 * PI * f * t) * attack * exp(-decayConst * t / d) * amp
            }
        }
        return toLoudPcm(buf, targetPeak = 0.92, drive = 1.30)
    }

    /** Яскравий латунний гонг №3 на 0 с (E4 = 329.63 Гц) з gong_preview.html. */
    private fun buildBrassGongPcm(): ShortArray {
        val buf = DoubleArray((SAMPLE_RATE * 1.92).toInt())
        addMalletStrike(buf, freqHz = 1450.0, q = 2.0, durSec = 0.024, gain = 0.38)
        val baseFreq = 329.63
        val ratios = doubleArrayOf(1.0, 1.498, 2.005, 2.75, 3.89, 5.12)
        val amps = doubleArrayOf(1.0, 0.56, 0.44, 0.30, 0.18, 0.10)
        val durs = doubleArrayOf(1.85, 1.40, 1.10, 0.78, 0.52, 0.34)
        val decayConst = ln(10000.0)
        val attackSec = 0.010
        val detuneBeat = 2.3

        for (p in ratios.indices) {
            val f = baseFreq * ratios[p]
            val amp = amps[p]
            val d = durs[p]
            val count = (d * SAMPLE_RATE).toInt().coerceAtMost(buf.size)
            val isFundamental = p == 0
            val hasBeat = p < 2
            val fBeat = f + detuneBeat * (p + 1)
            val dBeat = d * 0.92
            val beatAttack = attackSec * 1.4
            for (i in 0 until count) {
                val t = i.toDouble() / SAMPLE_RATE
                val attack = if (t < attackSec) t / attackSec else 1.0
                val env = attack * exp(-decayConst * t / d)
                val wave = if (isFundamental) (2.0 / PI) * asin(sin(2.0 * PI * f * t)) else sin(2.0 * PI * f * t)
                var sample = wave * env * amp
                if (hasBeat && t < dBeat) {
                    val attackB = if (t < beatAttack) t / beatAttack else 1.0
                    val envB = attackB * exp(-decayConst * t / dBeat)
                    sample += sin(2.0 * PI * fBeat * t) * envB * amp * 0.42
                }
                buf[i] += sample
            }
        }
        return toLoudPcm(buf, targetPeak = 0.99, drive = 1.65)
    }

    private fun addMalletStrike(buf: DoubleArray, freqHz: Double, q: Double, durSec: Double, gain: Double) {
        val len = (SAMPLE_RATE * durSec).toInt().coerceAtMost(buf.size)
        val rng = Random(freqHz.toInt() * 31 + 7)
        val w0 = 2.0 * PI * freqHz / SAMPLE_RATE
        val alpha = sin(w0) / (2.0 * q)
        val a0 = 1.0 + alpha
        val b0 = alpha / a0
        val b2 = -alpha / a0
        val a1 = (-2.0 * cos(w0)) / a0
        val a2 = (1.0 - alpha) / a0
        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0
        val tau = SAMPLE_RATE * (durSec * 0.25)
        for (i in 0 until len) {
            val x0 = (rng.nextDouble() * 2.0 - 1.0) * exp(-i / tau)
            val y0 = b0 * x0 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x0
            y2 = y1
            y1 = y0
            buf[i] += y0 * gain
        }
    }

    private fun toLoudPcm(buf: DoubleArray, targetPeak: Double, drive: Double): ShortArray {
        var peak = 0.0
        for (v in buf) {
            val a = kotlin.math.abs(v)
            if (a > peak) peak = a
        }
        val norm = if (peak > 1e-9) 1.0 / peak else 1.0
        val satNorm = 1.0 / tanh(drive)
        val out = ShortArray(buf.size)
        for (i in buf.indices) {
            val shaped = tanh(buf[i] * norm * drive) * satNorm
            out[i] = (shaped * targetPeak * Short.MAX_VALUE)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
    }

    private fun release() {
        runCatching {
            player?.setOnCompletionListener(null)
            player?.stop()
            player?.release()
        }
        player = null
    }

    fun stop() {
        release()
        isPlaying = false
        currentTrack = null
        currentTitle = ""
    }

    private companion object {
        /** Разделитель «uri‖имя» в prefs: в URI и именах файлов такого символа не бывает. */
        const val SEP = "‖"
        val AUDIO_EXT = setOf("mp3", "ogg", "m4a", "aac", "wav", "flac", "opus", "oga")
        const val SAMPLE_RATE = 44100
        const val WARNING_CACHE_KEY = 10
        const val GONG_CACHE_KEY = 0
    }
}
