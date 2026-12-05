package de.spiel1.neonhop

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Spielt Soundeffekte (SoundPool) und Musik (MediaPlayer, in Schleife).
 * Die Klänge werden beim ersten Start vom [Synth] erzeugt und als WAV im Cache abgelegt.
 * Fehler beim Abspielen werden nur protokolliert – das Spiel läuft immer weiter.
 */
class SoundEngine(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val pool = SoundPool.Builder().setMaxStreams(8).setAudioAttributes(attrs).build()
    private val sfxIds = mutableMapOf<Synth.Sfx, Int>()
    private val musicFiles = mutableMapOf<Synth.Track, File>()
    private var player: MediaPlayer? = null
    private var playingTrack: Synth.Track? = null
    private var wantedTrack: Synth.Track? = null
    private var paused = false

    var muted: Boolean = false
        set(value) {
            field = value
            if (value) stopMusic() else wantedTrack?.let { playMusic(it) }
        }

    init {
        scope.launch {
            // Erzeugen und Schreiben im Hintergrund (dauert nur Sekundenbruchteile, soll aber nicht ruckeln)
            val files = withContext(Dispatchers.Default) { renderAll() }
            files.first.forEach { (sfx, file) -> sfxIds[sfx] = pool.load(file.path, 1) }
            musicFiles.putAll(files.second)
            wantedTrack?.let { if (!paused) playMusic(it) }
        }
    }

    private fun renderAll(): Pair<Map<Synth.Sfx, File>, Map<Synth.Track, File>> {
        val dir = File(appContext.cacheDir, "audio_v$AUDIO_VERSION").apply { mkdirs() }
        fun file(name: String, render: () -> ShortArray): File {
            val f = File(dir, "$name.wav")
            if (!f.exists() || f.length() < 100) {
                val tmp = File(dir, "$name.tmp")
                tmp.writeBytes(Synth.wav(render()))
                tmp.renameTo(f)
            }
            return f
        }
        val sfx = Synth.Sfx.entries.associateWith { s -> file("sfx_${s.name.lowercase()}") { Synth.sfx(s) } }
        val music = Synth.Track.entries.associateWith { t -> file("music_${t.name.lowercase()}") { Synth.music(t) } }
        return sfx to music
    }

    /** [rate] verändert die Tonhöhe (1 = Original, 2 = eine Oktave höher, erlaubt 0,5…2). */
    fun play(s: Synth.Sfx, volume: Float = 0.8f, rate: Float = 1f) {
        if (muted || paused) return
        val id = sfxIds[s] ?: return // noch nicht geladen
        pool.play(id, volume, volume, 1, 0, rate.coerceIn(0.5f, 2f))
    }

    /** Abspielposition der Musik in Sekunden – oder null, wenn gerade keine Musik läuft. */
    fun musicPositionSeconds(): Float? {
        val p = player ?: return null
        return runCatching { if (p.isPlaying) p.currentPosition / 1000f else null }.getOrNull()
    }

    /** Musik von vorn beginnen (beim Start jeder Runde, damit Takt und Hindernisse zusammenpassen). */
    fun restartMusic() {
        player?.let { runCatching { it.seekTo(0) } }
    }

    /** Wechselt die Hintergrundmusik (oder null = Stille). */
    fun music(track: Synth.Track?) {
        wantedTrack = track
        if (track == null) { stopMusic(); return }
        if (track != playingTrack && !paused) playMusic(track)
    }

    private fun playMusic(track: Synth.Track) {
        if (muted) return
        val file = musicFiles[track] ?: return // noch nicht fertig erzeugt – wird nach dem Laden gestartet
        stopMusic()
        try {
            player = MediaPlayer().apply {
                setAudioAttributes(attrs)
                setDataSource(file.path)
                isLooping = true
                setVolume(MUSIC_VOLUME, MUSIC_VOLUME)
                prepare()
                start()
            }
            playingTrack = track
        } catch (e: Exception) {
            Log.w("NeonHop", "Musik konnte nicht gestartet werden", e)
            stopMusic()
        }
    }

    private fun stopMusic() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        playingTrack = null
    }

    fun onPause() {
        paused = true
        player?.let { runCatching { if (it.isPlaying) it.pause() } }
        pool.autoPause()
    }

    fun onResume() {
        paused = false
        pool.autoResume()
        val p = player
        if (p != null) runCatching { p.start() } else wantedTrack?.let { playMusic(it) }
    }

    fun release() {
        stopMusic()
        pool.release()
        scope.cancel()
    }

    private companion object {
        const val MUSIC_VOLUME = 0.45f
        /** Erhöhen, wenn sich die Klänge im Synth ändern, damit alte Dateien im Cache ersetzt werden. */
        const val AUDIO_VERSION = 4
    }
}
