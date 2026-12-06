package de.spiel1.neonhop

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.AVFAudio.setActive
import platform.Foundation.NSData
import platform.Foundation.create

/**
 * iPhone-Sound: dieselben im Code erzeugten Klänge wie auf Android ([Synth]), abgespielt mit AVAudioPlayer.
 * Fehler werden verschluckt – das Spiel läuft immer weiter.
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class IosSound : GameSound {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val sfxData = mutableMapOf<Synth.Sfx, NSData>()
    private val pools = mutableMapOf<Synth.Sfx, MutableList<AVAudioPlayer>>()
    private val musicData = mutableMapOf<Synth.Track, NSData>()
    private var player: AVAudioPlayer? = null
    private var playingTrack: Synth.Track? = null
    private var wantedTrack: Synth.Track? = null
    private var paused = false

    override var muted: Boolean = false
        set(value) {
            field = value
            if (value) stopMusic() else wantedTrack?.let { playMusic(it) }
        }

    init {
        runCatching {
            // "Ambient": respektiert den Stumm-Schalter und mischt sich mit anderer Musik
            AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryAmbient, null)
            AVAudioSession.sharedInstance().setActive(true, null)
        }
        scope.launch {
            val (sfx, music) = withContext(Dispatchers.Default) {
                Synth.Sfx.entries.associateWith { Synth.wav(Synth.sfx(it)) } to
                    Synth.Track.entries.associateWith { Synth.wav(Synth.music(it)) }
            }
            sfx.forEach { (s, bytes) -> sfxData[s] = bytes.toNSData() }
            music.forEach { (t, bytes) -> musicData[t] = bytes.toNSData() }
            wantedTrack?.let { if (!paused) playMusic(it) }
        }
    }

    override fun play(s: Synth.Sfx, volume: Float, rate: Float) {
        if (muted || paused) return
        val data = sfxData[s] ?: return // noch nicht erzeugt
        val pool = pools.getOrPut(s) { mutableListOf() }
        val p = pool.firstOrNull { !it.playing } ?: if (pool.size < 4) newPlayer(data)?.also { pool += it } else pool.first()
        p ?: return
        p.volume = volume
        p.rate = rate.coerceIn(0.5f, 2f)
        p.currentTime = 0.0
        p.play()
    }

    private fun newPlayer(data: NSData): AVAudioPlayer? =
        runCatching { AVAudioPlayer(data = data, error = null).apply { enableRate = true; prepareToPlay() } }.getOrNull()

    override fun musicPositionSeconds(): Float? {
        val p = player ?: return null
        return if (p.playing) p.currentTime.toFloat() else null
    }

    override fun restartMusic() {
        player?.currentTime = 0.0
    }

    override fun music(track: Synth.Track?) {
        wantedTrack = track
        if (track == null) { stopMusic(); return }
        if (track != playingTrack && !paused) playMusic(track)
    }

    private fun playMusic(track: Synth.Track) {
        if (muted) return
        val data = musicData[track] ?: return // wird nach dem Erzeugen gestartet
        stopMusic()
        player = runCatching {
            AVAudioPlayer(data = data, error = null).apply {
                numberOfLoops = -1
                volume = MUSIC_VOLUME
                prepareToPlay()
                play()
            }
        }.getOrNull()
        playingTrack = if (player != null) track else null
    }

    private fun stopMusic() {
        player?.stop()
        player = null
        playingTrack = null
    }

    override fun onPause() {
        paused = true
        player?.pause()
    }

    override fun onResume() {
        paused = false
        val p = player
        if (p != null) { if (!muted) p.play() } else wantedTrack?.let { playMusic(it) }
    }

    override fun release() {
        stopMusic()
        pools.clear()
        scope.cancel()
    }

    private companion object {
        const val MUSIC_VOLUME = 0.45f
    }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun ByteArray.toNSData(): NSData = usePinned {
    NSData.create(bytes = it.addressOf(0), length = size.toULong())
}
