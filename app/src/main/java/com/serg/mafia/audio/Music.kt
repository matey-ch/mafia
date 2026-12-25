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
            saveSelection(phase, selection(phase).filter { it != track.uri })
        }
        saveLibrary()
        currentTrack?.let { play(it, restart = true) }
    }

    fun clearLibrary() {
        library.clear()
        Track.entries.forEach { saveSelection(it, emptyList()) }
        saveLibrary()
        stop()
    }

    // ── назначение музыки фазам ──────────────────────────────────────────────
    /** По умолчанию звучит только ночь: день и голосование идут в тишине. */
    private fun defaultMode(track: Track) =
        if (track == Track.NIGHT) PhaseMode.BUILTIN else PhaseMode.SILENCE

    fun mode(track: Track): PhaseMode = runCatching {
        PhaseMode.valueOf(prefs.getString("mode_${track.prefKey}", null) ?: defaultMode(track).name)
    }.onFailure { CrashReporter.recordException(it) }.getOrDefault(defaultMode(track))

    fun setMode(track: Track, mode: PhaseMode) {
        prefs.edit().putString("mode_${track.prefKey}", mode.name).apply()
        if (currentTrack == track) play(track, restart = true)
    }

    fun selection(track: Track): List<String> =
        prefs.getString("sel_${track.prefKey}", "")!!.split("\n").filter { it.isNotBlank() }

    private fun saveSelection(track: Track, uris: List<String>) {
        prefs.edit().putString("sel_${track.prefKey}", uris.joinToString("\n")).apply()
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
     * Відлік таймера (гучний):
     * - 10..1 с: спадна гамма мі-мажор (G#5 → E4), теплі чіткі біпи
     * - 0 с: один яскравий настільний дзвінок E6 (1318.51 Гц)
     * - половина часу (≥30 с): маленький низький біп B3 (246.94 Гц)
     */
    fun countdownTick(secondsLeft: Int) {
        if (secondsLeft !in 1..10) return
        audioPool.execute {
            runCatching {
                val pcm = synchronized(pcmCache) {
                    pcmCache.getOrPut(secondsLeft) { buildCountdownPcm(secondsLeft) }
                }
                playPcm(pcm)
            }.onFailure { CrashReporter.recordException(it) }
        }
    }

    /** Маленький низький біп на половині часу для таймерів 30 с і довших. */
    fun countdownHalfway() {
        audioPool.execute {
            runCatching {
                val pcm = synchronized(pcmCache) {
                    pcmCache.getOrPut(HALFWAY_CACHE_KEY) { buildCountdownPcm(HALFWAY_CACHE_KEY) }
                }
                playPcm(pcm)
            }.onFailure { CrashReporter.recordException(it) }
        }
    }

    /** Один гучний яскравий настільний дзвінок на 0 секунд (E6), накладається поверх музики. */
    fun countdownZero() {
        audioPool.execute {
            runCatching {
                val pcm = synchronized(pcmCache) {
                    pcmCache.getOrPut(0) { buildCountdownPcm(0) }
                }
                playPcm(pcm)
            }.onFailure { CrashReporter.recordException(it) }
        }
    }

    /** Сильна вібрація рівня будильника: короткий різкий імпульс на 10/5 с і подвійний на 0 с. */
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

    private fun buildCountdownPcm(sec: Int): ShortArray = when (sec) {
        HALFWAY_CACHE_KEY -> {
            val buf = DoubleArray((SAMPLE_RATE * 0.30).toInt())
            addPianoScaleTone(buf, freqHz = 246.94, durSec = 0.28) // B3 — помітний низький біп
            toLoudPcm(buf, targetPeak = 0.94, drive = 1.40)
        }
        0 -> {
            val buf = DoubleArray((SAMPLE_RATE * 1.78).toInt())
            addDeskBell(buf, startSec = 0.0, baseFreq = 1318.51, gain = 1.0) // E6 — один яскравий дзвінок
            toLoudPcm(buf, targetPeak = 0.99, drive = 1.5)
        }
        in 1..10 -> {
            val freq = SCALE_10_TO_1[10 - sec]
            val buf = DoubleArray((SAMPLE_RATE * 0.42).toInt())
            addPianoScaleTone(buf, freqHz = freq, durSec = 0.40)
            toLoudPcm(buf, targetPeak = if (sec <= 3) 0.90 else 0.78, drive = 1.15)
        }
        else -> ShortArray(0)
    }

    private fun addStrikeClick(buf: DoubleArray, startSec: Double, freqHz: Double, gain: Double) {
        val startIdx = (startSec * SAMPLE_RATE).toInt()
        val len = (SAMPLE_RATE * 0.018).toInt()
        val rng = Random(freqHz.toInt() * 31 + 7)
        val w0 = 2.0 * PI * freqHz / SAMPLE_RATE
        val q = 2.5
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
        val tau = SAMPLE_RATE * 0.004
        for (i in 0 until len) {
            val idx = startIdx + i
            if (idx >= buf.size) break
            val x0 = (rng.nextDouble() * 2.0 - 1.0) * exp(-i / tau)
            val y0 = b0 * x0 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x0
            y2 = y1
            y1 = y0
            buf[idx] += y0 * gain
        }
    }

    private fun addSmallBell(buf: DoubleArray, startSec: Double, baseFreq: Double, durSec: Double, gain: Double) {
        addStrikeClick(buf, startSec, baseFreq * 2.4, gain * 0.25)
        val ratios = doubleArrayOf(1.0, 2.0, 2.756, 4.07, 5.40)
        val amps = doubleArrayOf(1.0, 0.48, 0.30, 0.18, 0.10)
        val decs = doubleArrayOf(1.0, 0.72, 0.50, 0.32, 0.22)
        val startIdx = (startSec * SAMPLE_RATE).toInt()
        val decayConst = ln(10000.0)
        val attackSec = 0.003

        for (p in ratios.indices) {
            val f = baseFreq * ratios[p]
            val amp = gain * amps[p]
            val d = durSec * decs[p]
            val count = (d * SAMPLE_RATE).toInt()
            val hasBeat = p < 2
            val fBeat = f + if (p == 0) 2.4 else 4.2
            val dBeat = d * 0.9
            for (i in 0 until count) {
                val idx = startIdx + i
                if (idx >= buf.size) break
                val t = i.toDouble() / SAMPLE_RATE
                val attack = if (t < attackSec) t / attackSec else 1.0
                val env = attack * exp(-decayConst * t / d)
                var sample = sin(2.0 * PI * f * t) * env * amp
                if (hasBeat && t < dBeat) {
                    val envBeat = attack * exp(-decayConst * t / dBeat)
                    sample += sin(2.0 * PI * fBeat * t) * envBeat * amp * 0.45
                }
                buf[idx] += sample
            }
        }
    }

    private fun addDeskBell(buf: DoubleArray, startSec: Double, baseFreq: Double, gain: Double) {
        addStrikeClick(buf, startSec, 4200.0, gain * 0.40)
        val ratios = doubleArrayOf(1.0, 2.0, 2.42, 3.16, 4.08, 5.44)
        val amps = doubleArrayOf(1.0, 0.52, 0.42, 0.26, 0.20, 0.12)
        val durs = doubleArrayOf(1.7, 1.2, 0.85, 0.62, 0.42, 0.28)
        val startIdx = (startSec * SAMPLE_RATE).toInt()
        val decayConst = ln(10000.0)
        val attackSec = 0.002

        for (p in ratios.indices) {
            val f = baseFreq * ratios[p]
            val amp = gain * amps[p]
            val d = durs[p]
            val count = (d * SAMPLE_RATE).toInt()
            val dBeat = d * 0.9
            for (i in 0 until count) {
                val idx = startIdx + i
                if (idx >= buf.size) break
                val t = i.toDouble() / SAMPLE_RATE
                val attack = if (t < attackSec) t / attackSec else 1.0
                val env = attack * exp(-decayConst * t / d)
                var sample = sin(2.0 * PI * f * t) * env * amp
                if (p == 0 && t < dBeat) {
                    val envBeat = attack * exp(-decayConst * t / dBeat)
                    sample += sin(2.0 * PI * (baseFreq + 3.2) * t) * envBeat * (gain * 0.5)
                }
                buf[idx] += sample
            }
        }
    }

    private fun addPianoScaleTone(buf: DoubleArray, freqHz: Double, durSec: Double) {
        val count = (durSec * SAMPLE_RATE).toInt().coerceAtMost(buf.size)
        val decayConst = ln(10000.0)
        val envDur = 0.42
        val attackSec = 0.009
        val startCutoff = freqHz * 3.4
        val endCutoff = freqHz * 1.25
        val cutoffRatio = endCutoff / startCutoff

        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0
        val q = 0.7071

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val tri = (2.0 / PI) * asin(sin(2.0 * PI * freqHz * t))
            val h2 = sin(2.0 * PI * freqHz * 2.0 * t)
            val x0 = tri + h2

            val frac = (t / envDur).coerceIn(0.0, 1.0)
            val fc = (startCutoff * Math.pow(cutoffRatio, frac)).coerceIn(40.0, SAMPLE_RATE * 0.45)
            val w0 = 2.0 * PI * fc / SAMPLE_RATE
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val a0 = 1.0 + alpha
            val b0 = ((1.0 - cosW0) * 0.5) / a0
            val b1 = (1.0 - cosW0) / a0
            val b2 = b0
            val a1 = (-2.0 * cosW0) / a0
            val a2 = (1.0 - alpha) / a0

            val y0 = b0 * x0 + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x0
            y2 = y1
            y1 = y0

            val attack = if (t < attackSec) t / attackSec else 1.0
            val env = attack * exp(-decayConst * (t / envDur))
            buf[i] += y0 * env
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
        const val HALFWAY_CACHE_KEY = -1
        /** Спадна гамма мі-мажор для відліку 10→1 с: G#5, F#5, E5, D#5, C#5, B4, A4, G#4, F#4, E4. */
        val SCALE_10_TO_1 = doubleArrayOf(
            830.61, // 10: G#5
            739.99, // 9: F#5
            659.25, // 8: E5
            622.25, // 7: D#5
            554.37, // 6: C#5
            493.88, // 5: B4
            440.00, // 4: A4
            415.30, // 3: G#4
            369.99, // 2: F#4
            329.63, // 1: E4
        )
    }
}
