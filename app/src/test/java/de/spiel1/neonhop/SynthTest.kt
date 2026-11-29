package de.spiel1.neonhop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class SynthTest {
    private fun rms(pcm: ShortArray) = sqrt(pcm.fold(0.0) { a, s -> a + s.toDouble() * s } / pcm.size)

    @Test fun everySoundEffectIsAudibleShortAndNotClipping() {
        for (s in Synth.Sfx.entries) {
            val pcm = Synth.sfx(s)
            val seconds = pcm.size / Synth.RATE.toDouble()
            assertTrue("$s Länge $seconds s", seconds in 0.1..2.5)
            assertTrue("$s zu leise", rms(pcm) > 1500)
            assertTrue("$s übersteuert", pcm.all { abs(it.toInt()) <= 32000 })
        }
    }

    @Test fun musicLoopsHaveExpectedLengthAndLevel() {
        for (t in Synth.Track.entries) {
            val pcm = Synth.music(t)
            val bpm = if (t == Synth.Track.BOSS) 140.0 else 112.0
            val expected = 8 * 4 * 60.0 / bpm
            assertEquals(expected, pcm.size / Synth.RATE.toDouble(), 0.01)
            val level = rms(pcm)
            assertTrue("$t Pegel $level", level in 2000.0..20000.0)
            // keine langen Pausen (Stille > 0,5 s) in der Schleife
            var silent = 0; var maxSilent = 0
            for (s in pcm) { if (abs(s.toInt()) < 200) silent++ else silent = 0; maxSilent = maxOf(maxSilent, silent) }
            assertTrue("$t hat Lücken", maxSilent < Synth.RATE / 2)
        }
    }

    @Test fun wavHeaderIsValid() {
        val wav = Synth.wav(ShortArray(100) { (it * 100).toShort() })
        assertEquals("RIFF", String(wav, 0, 4))
        assertEquals("WAVE", String(wav, 8, 4))
        assertEquals("data", String(wav, 36, 4))
        assertEquals(44 + 200, wav.size)
        val rate = (wav[24].toInt() and 0xFF) or ((wav[25].toInt() and 0xFF) shl 8) or ((wav[26].toInt() and 0xFF) shl 16)
        assertEquals(Synth.RATE, rate)
    }

    /** Legt alle Klänge als WAV nach app/build/audio-preview (zum Probehören am PC). */
    @Test fun writePreviewFiles() {
        val dir = java.io.File("build/audio-preview").apply { mkdirs() }
        Synth.Track.entries.forEach { java.io.File(dir, "musik_${it.name.lowercase()}.wav").writeBytes(Synth.wav(Synth.music(it))) }
        Synth.Sfx.entries.forEach { java.io.File(dir, "effekt_${it.name.lowercase()}.wav").writeBytes(Synth.wav(Synth.sfx(it))) }
        assertTrue(dir.listFiles()!!.size >= Synth.Sfx.entries.size + Synth.Track.entries.size)
    }
}
