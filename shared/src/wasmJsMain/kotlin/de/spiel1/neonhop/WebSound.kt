package de.spiel1.neonhop

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/*
 * Web-Audio: dieselben im Code erzeugten Klänge wie auf Android ([Synth]).
 * Die PCM-Daten gehen als Float-Samples an kleine JavaScript-Helfer (siehe index.html: window.neonAudio).
 * Safari spielt erst nach der ersten Berührung Ton ab – das erledigt index.html automatisch.
 */

@JsName("Float32Array")
private external class Float32Array(length: Int) : JsAny

private fun setSample(a: Float32Array, i: Int, v: Float): Unit = js("a[i] = v")
private fun jsRegisterSfx(name: String, data: Float32Array, rate: Int): Unit = js("window.neonAudio && window.neonAudio.registerSfx(name, data, rate)")
private fun jsRegisterMusic(name: String, data: Float32Array, rate: Int): Unit = js("window.neonAudio && window.neonAudio.registerMusic(name, data, rate)")
private fun jsPlay(name: String, volume: Float, rate: Float): Unit = js("window.neonAudio && window.neonAudio.play(name, volume, rate)")
private fun jsMusic(name: String?): Unit = js("window.neonAudio && window.neonAudio.music(name)")
private fun jsMusicPos(): Double = js("window.neonAudio ? window.neonAudio.musicPos() : -1")
private fun jsRestart(): Unit = js("window.neonAudio && window.neonAudio.restartMusic()")
private fun jsSetPaused(p: Boolean): Unit = js("window.neonAudio && window.neonAudio.setPaused(p)")

private fun ShortArray.toFloat32(): Float32Array {
    val a = Float32Array(size)
    for (i in indices) setSample(a, i, this[i] / 32768f)
    return a
}

class WebSound : GameSound {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val ready = mutableSetOf<String>()
    private var wantedTrack: Synth.Track? = null

    override var muted: Boolean = false
        set(value) {
            field = value
            jsMusic(if (value) null else wantedTrack?.name)
        }

    init {
        scope.launch {
            // Erst die kurzen Effekte, dann die Musik – zwischendurch Pausen, damit das Spiel flüssig startet
            for (s in Synth.Sfx.entries) {
                jsRegisterSfx(s.name, Synth.sfx(s).toFloat32(), Synth.RATE); ready += s.name; yield()
            }
            for (t in Synth.Track.entries) {
                jsRegisterMusic(t.name, Synth.music(t).toFloat32(), Synth.RATE); yield()
            }
            if (!muted) jsMusic(wantedTrack?.name)
        }
    }

    override fun play(s: Synth.Sfx, volume: Float, rate: Float) {
        if (muted || s.name !in ready) return
        jsPlay(s.name, volume, rate.coerceIn(0.5f, 2f))
    }

    override fun musicPositionSeconds(): Float? = jsMusicPos().takeIf { it >= 0 }?.toFloat()

    override fun restartMusic() = jsRestart()

    override fun music(track: Synth.Track?) {
        if (track == wantedTrack) return
        wantedTrack = track
        if (!muted) jsMusic(track?.name)
    }

    override fun onPause() = jsSetPaused(true)
    override fun onResume() = jsSetPaused(false)

    override fun release() {
        jsMusic(null)
        scope.cancel()
    }
}
