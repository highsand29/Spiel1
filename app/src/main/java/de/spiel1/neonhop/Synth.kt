package de.spiel1.neonhop

import java.io.ByteArrayOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Kleiner Software-Synthesizer: erzeugt alle Soundeffekte und die Musik direkt im Code.
 * Dadurch braucht das Spiel keine Audiodateien (und es gibt keine Lizenzfragen).
 *
 * Alles wird als Mono-PCM (16 Bit, [RATE] Hz) erzeugt und kann mit [wav] in eine WAV-Datei verpackt werden.
 */
object Synth {
    const val RATE = 22050

    enum class Sfx {
        JUMP, DOUBLE_JUMP, COIN, CRASH, GAME_OVER, CHECKPOINT, EXTRA_LIFE, REVERSE, GRAVITY,
        BOSS_APPEAR, BOSS_SHOT, BOSS_HIT, BOSS_DEFEATED, VICTORY,
        GOODIE_READY, POWER_UP, POWER_DOWN, SMASH, BIG_COIN,
    }

    enum class Track { MAIN, BOSS }

    // ---------------- Grundbausteine ----------------

    private fun noteHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

    private fun square(phase: Double, duty: Double = 0.5) = if ((phase % 1.0) < duty) 1.0 else -1.0
    private fun saw(phase: Double) = 2.0 * (phase % 1.0) - 1.0
    private fun triangle(phase: Double) = 1.0 - 4.0 * abs((phase % 1.0) - 0.5)

    /** Mischpuffer in Fließkomma; am Ende weich begrenzt und in 16 Bit gewandelt. */
    private class Buffer(seconds: Double) {
        val data = DoubleArray((seconds * RATE).toInt())

        /** Ton mit Frequenzverlauf [hz](t), Wellenform [wave] und Hüllkurve (Attack/Decay exponentiell). */
        fun tone(
            start: Double, length: Double, volume: Double,
            hz: (Double) -> Double,
            wave: (Double) -> Double,
            attack: Double = 0.005, decay: Double = length,
        ) {
            val s0 = (start * RATE).toInt()
            val n = (length * RATE).toInt()
            var phase = 0.0
            for (i in 0 until n) {
                val idx = s0 + i
                if (idx < 0 || idx >= data.size) continue
                val t = i.toDouble() / RATE
                phase += hz(t) / RATE
                val env = min1(t / attack) * exp(-t / decay * 3.0) * min1((length - t) / 0.01)
                data[idx] += volume * env * wave(phase)
            }
        }

        /** Rauschen mit einfachem Tiefpass ([brightness] 0..1). */
        fun noise(start: Double, length: Double, volume: Double, brightness: Double, seed: Int, decay: Double = length) {
            val rnd = Random(seed)
            val s0 = (start * RATE).toInt()
            val n = (length * RATE).toInt()
            var lp = 0.0
            for (i in 0 until n) {
                val idx = s0 + i
                if (idx < 0 || idx >= data.size) continue
                val t = i.toDouble() / RATE
                lp += (rnd.nextDouble(-1.0, 1.0) - lp) * brightness
                data[idx] += volume * lp * exp(-t / decay * 3.0) * min1((length - t) / 0.005)
            }
        }

        fun toPcm(gain: Double = 1.0): ShortArray = ShortArray(data.size) { i ->
            (tanh(data[i] * gain) * 32000).toInt().toShort()
        }

        private fun min1(v: Double) = if (v < 1.0) v.coerceAtLeast(0.0) else 1.0
    }

    // ---------------- Soundeffekte ----------------

    fun sfx(s: Sfx): ShortArray = extraSfx(s) ?: when (s) {
        // Sprünge sind gestimmte Töne (A5 / E6) – die Oberfläche passt die Tonhöhe an den laufenden Akkord an
        Sfx.JUMP -> Buffer(0.22).apply {
            tone(0.0, 0.22, 0.4, { t -> noteHz(81) * (1 + 0.06 * exp(-t * 40)) }, { square(it, 0.25) }, decay = 0.16)
            tone(0.0, 0.22, 0.18, { noteHz(93) }, ::triangle, decay = 0.1)
        }.toPcm()
        Sfx.DOUBLE_JUMP -> Buffer(0.24).apply {
            tone(0.0, 0.24, 0.38, { t -> noteHz(88) * (1 + 0.06 * exp(-t * 40)) }, { square(it, 0.125) }, decay = 0.18)
            tone(0.0, 0.24, 0.18, { noteHz(100) }, ::triangle, decay = 0.12)
        }.toPcm()
        Sfx.COIN -> Buffer(0.22).apply {
            tone(0.0, 0.06, 0.35, { 988.0 }, { square(it, 0.5) })
            tone(0.055, 0.16, 0.35, { 1319.0 }, { square(it, 0.5) }, decay = 0.12)
        }.toPcm()
        Sfx.CRASH -> Buffer(0.55).apply {
            noise(0.0, 0.5, 0.9, 0.35, seed = 1, decay = 0.35)
            tone(0.0, 0.45, 0.6, { t -> 180.0 * exp(-t * 4) + 40.0 }, ::triangle, decay = 0.35)
        }.toPcm(1.3)
        Sfx.GAME_OVER -> Buffer(1.3).apply {
            listOf(67, 63, 60, 55).forEachIndexed { i, m ->
                tone(i * 0.25, 0.4, 0.35, { noteHz(m) * (1 + 0.01 * sin(it * 30)) }, ::saw, decay = 0.35)
            }
        }.toPcm()
        Sfx.CHECKPOINT -> Buffer(0.5).apply {
            listOf(72, 76, 79, 84).forEachIndexed { i, m ->
                tone(i * 0.07, 0.2, 0.3, { noteHz(m) }, ::triangle, decay = 0.18)
            }
        }.toPcm()
        Sfx.EXTRA_LIFE -> Buffer(0.8).apply {
            listOf(72, 76, 79, 84, 88, 91).forEachIndexed { i, m ->
                tone(i * 0.08, 0.3, 0.3, { noteHz(m) }, { square(it, 0.25) }, decay = 0.25)
            }
        }.toPcm()
        Sfx.REVERSE -> Buffer(0.45).apply {
            tone(0.0, 0.45, 0.4, { t -> 900.0 - 1500.0 * t + 2500.0 * t * t }, { square(it, 0.3) }, decay = 0.4)
            noise(0.0, 0.4, 0.3, 0.08, seed = 2, decay = 0.3)
        }.toPcm()
        Sfx.GRAVITY -> Buffer(0.6).apply {
            tone(0.0, 0.6, 0.5, { t -> 300.0 + 500.0 * t + 80.0 * sin(t * 50) }, ::triangle, decay = 0.5)
            tone(0.0, 0.6, 0.25, { t -> 600.0 + 1000.0 * t }, { square(it, 0.5) }, decay = 0.3)
        }.toPcm()
        Sfx.BOSS_APPEAR -> Buffer(1.6).apply {
            tone(0.0, 1.6, 0.6, { t -> 55.0 + 6.0 * sin(t * 18) }, ::saw, attack = 0.2, decay = 1.6)
            tone(0.0, 1.6, 0.4, { t -> 82.5 + 9.0 * sin(t * 18) }, ::saw, attack = 0.2, decay = 1.6)
            noise(0.0, 1.5, 0.3, 0.03, seed = 4, decay = 1.5)
        }.toPcm(1.2)
        Sfx.BOSS_SHOT -> Buffer(0.25).apply {
            tone(0.0, 0.25, 0.45, { t -> 420.0 * exp(-t * 9) + 70.0 }, { square(it, 0.5) }, decay = 0.2)
        }.toPcm()
        Sfx.BOSS_HIT -> Buffer(0.5).apply {
            noise(0.0, 0.3, 0.7, 0.5, seed = 5, decay = 0.15)
            tone(0.0, 0.5, 0.5, { 140.0 }, ::square, decay = 0.3)
            tone(0.0, 0.5, 0.3, { 211.0 }, ::triangle, decay = 0.4)
        }.toPcm(1.2)
        Sfx.BOSS_DEFEATED -> Buffer(2.0).apply {
            for (i in 0 until 6) noise(i * 0.28, 0.6, 0.8, 0.3, seed = 10 + i, decay = 0.4)
            tone(0.0, 2.0, 0.5, { t -> 200.0 * exp(-t * 1.5) + 30.0 }, ::saw, decay = 1.8)
        }.toPcm(1.3)
        Sfx.VICTORY -> Buffer(2.2).apply {
            val melody = listOf(60 to 0.0, 64 to 0.15, 67 to 0.3, 72 to 0.45, 67 to 0.7, 72 to 0.85)
            melody.forEach { (m, t0) -> tone(t0, 0.35, 0.3, { noteHz(m) }, { square(it, 0.25) }, decay = 0.3) }
            listOf(72, 76, 79, 84).forEach { m -> tone(1.05, 1.1, 0.18, { noteHz(m) }, ::saw, attack = 0.02, decay = 1.1) }
        }.toPcm()
        else -> error("unbekannter Effekt $s")
    }

    private fun extraSfx(s: Sfx): ShortArray? = when (s) {
        Sfx.GOODIE_READY -> Buffer(0.55).apply {
            listOf(79, 84, 88, 91, 96).forEachIndexed { i, m ->
                tone(i * 0.05, 0.3, 0.22, { noteHz(m) }, ::triangle, decay = 0.25)
                tone(i * 0.05, 0.3, 0.1, { noteHz(m + 12) }, { square(it, 0.125) }, decay = 0.15)
            }
        }.toPcm()
        Sfx.POWER_UP -> Buffer(0.6).apply {
            tone(0.0, 0.6, 0.4, { t -> 200.0 * 2.0.pow(t * 5) }, { square(it, 0.25) }, decay = 0.6)
            tone(0.0, 0.6, 0.2, { t -> 300.0 * 2.0.pow(t * 5) }, ::triangle, decay = 0.6)
        }.toPcm()
        Sfx.POWER_DOWN -> Buffer(0.5).apply {
            tone(0.0, 0.5, 0.35, { t -> 900.0 * 2.0.pow(-t * 5) }, { square(it, 0.25) }, decay = 0.45)
        }.toPcm()
        Sfx.SMASH -> Buffer(0.3).apply {
            noise(0.0, 0.3, 0.8, 0.6, seed = 20, decay = 0.15)
            tone(0.0, 0.25, 0.4, { t -> 600.0 * exp(-t * 12) + 100.0 }, ::square, decay = 0.15)
        }.toPcm(1.2)
        Sfx.BIG_COIN -> Buffer(0.9).apply {
            // Münz-Regen: schnelle, steigende Glöckchen
            listOf(76, 79, 83, 88, 91, 95, 100).forEachIndexed { i, m ->
                tone(i * 0.06, 0.25, 0.25, { noteHz(m) }, { square(it, 0.5) }, decay = 0.2)
                tone(i * 0.06, 0.4, 0.12, { noteHz(m + 12) }, ::triangle, decay = 0.35)
            }
        }.toPcm()
        else -> null
    }

    // ---------------- Musik ----------------

    /**
     * Synthwave-Schleife. MAIN: 112 BPM, a-Moll (Am–F–C–G), Bass, Arpeggio, Schlagzeug, ab Takt 5 Melodie.
     * BOSS: 140 BPM, d-Moll (Dm–B♭–Gm–A), treibender Bass, härter.
     */
    fun music(track: Track): ShortArray {
        val boss = track == Track.BOSS
        val bpm = if (boss) 140.0 else 112.0
        val beat = 60.0 / bpm
        val bars = 8
        val buf = Buffer(bars * 4 * beat)

        // Akkorde als MIDI-Grundton + Moll/Dur
        val chords = if (boss) listOf(50 to false, 46 to true, 43 to false, 45 to true)
        else listOf(45 to false, 41 to true, 48 to true, 43 to true)

        for (bar in 0 until bars) {
            val (root, major) = chords[bar % 4]
            val third = if (major) 4 else 3
            val chordTones = listOf(0, third, 7, 12)
            val t0 = bar * 4 * beat

            // Bass: Achtel, Oktavsprung
            for (i in 0 until 8) {
                val m = root - 12 + if (i % 2 == 1 && !boss) 12 else 0
                buf.tone(t0 + i * beat / 2, beat / 2 * 0.9, if (boss) 0.32 else 0.28, { noteHz(m) }, ::saw, decay = beat * 0.6)
            }
            // Arpeggio: Sechzehntel
            for (i in 0 until 16) {
                val m = root + 12 + chordTones[i % 4] + if (boss && i % 8 >= 4) 12 else 0
                buf.tone(t0 + i * beat / 4, beat / 4 * 0.8, 0.10, { noteHz(m) }, { square(it, 0.25) }, decay = beat * 0.25)
            }
            // Fläche (leise Sägezahn-Akkord)
            if (!boss) for (ct in listOf(0, third, 7)) {
                buf.tone(t0, 4 * beat, 0.05, { noteHz(root + 24 + ct) * (1 + 0.003 * sin(it * 9)) }, ::saw, attack = 0.3, decay = 6 * beat)
            }
            // Schlagzeug
            for (b in 0 until 4) {
                val tb = t0 + b * beat
                buf.tone(tb, 0.25, 0.9, { t -> 150.0 * exp(-t * 25) + 45.0 }, { sin(2 * PI * it) }, decay = 0.2) // Kick
                if (boss) buf.tone(tb + beat / 2, 0.2, 0.6, { t -> 150.0 * exp(-t * 25) + 45.0 }, { sin(2 * PI * it) }, decay = 0.15)
                if (b % 2 == 1) buf.noise(tb, 0.18, 0.45, 0.55, seed = bar * 10 + b, decay = 0.12) // Snare
                for (h in 0 until 2) buf.noise(tb + h * beat / 2, 0.04, 0.18, 0.95, seed = 1000 + bar * 10 + b * 2 + h, decay = 0.03) // Hi-Hat
            }
        }

        // Melodie in der zweiten Hälfte
        val melody = if (boss) listOf(
            74, -1, 72, 74, 77, -1, 76, 74, 70, -1, 72, 74, 69, -1, 73, -1,
        ) else listOf(
            76, -1, 74, 72, 77, -1, 76, 74, 72, -1, 71, 72, 74, -1, 71, -1,
        )
        val half = bars / 2
        for ((i, m) in melody.withIndex()) {
            if (m < 0) continue
            val t = (half * 4 + i) * beat
            buf.tone(t, beat * 0.95, 0.16, { tt -> noteHz(m) * (1 + 0.006 * sin(tt * 35)) }, { square(it, 0.5) }, attack = 0.01, decay = beat * 1.5)
        }
        return buf.toPcm(0.9)
    }

    // ---------------- WAV ----------------

    /** Verpackt PCM-Daten als WAV-Datei (RIFF, 16 Bit mono). */
    fun wav(pcm: ShortArray): ByteArray {
        val out = ByteArrayOutputStream(44 + pcm.size * 2)
        fun int32(v: Int) { out.write(v and 0xFF); out.write(v shr 8 and 0xFF); out.write(v shr 16 and 0xFF); out.write(v shr 24 and 0xFF) }
        fun int16(v: Int) { out.write(v and 0xFF); out.write(v shr 8 and 0xFF) }
        val dataBytes = pcm.size * 2
        out.write("RIFF".toByteArray()); int32(36 + dataBytes); out.write("WAVE".toByteArray())
        out.write("fmt ".toByteArray()); int32(16); int16(1); int16(1); int32(RATE); int32(RATE * 2); int16(2); int16(16)
        out.write("data".toByteArray()); int32(dataBytes)
        for (s in pcm) int16(s.toInt())
        return out.toByteArray()
    }
}
