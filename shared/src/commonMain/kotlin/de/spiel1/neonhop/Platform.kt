package de.spiel1.neonhop

import androidx.compose.runtime.Composable

/*
 * Alles, was Android und iPhone unterschiedlich machen. Der Rest des Spiels ist gemeinsamer Code.
 * Umsetzungen: androidMain/PlatformAndroid.kt und iosMain/PlatformIos.kt.
 */

/** Einfacher Schlüssel-Wert-Speicher (Android: SharedPreferences, iPhone: NSUserDefaults). */
interface Prefs {
    fun getInt(key: String, default: Int): Int
    fun getFloat(key: String, default: Float): Float
    fun getBoolean(key: String, default: Boolean): Boolean
    fun getString(key: String, default: String?): String?
    fun edit(): PrefsEditor
}

interface PrefsEditor {
    fun putInt(key: String, value: Int): PrefsEditor
    fun putFloat(key: String, value: Float): PrefsEditor
    fun putBoolean(key: String, value: Boolean): PrefsEditor
    fun putString(key: String, value: String?): PrefsEditor
    fun apply()
}

/** Soundeffekte und Musik (Android: SoundPool/MediaPlayer, iPhone: AVAudioPlayer). */
interface GameSound {
    var muted: Boolean
    /** [rate] verändert die Tonhöhe (1 = Original, 2 = eine Oktave höher, erlaubt 0,5…2). */
    fun play(s: Synth.Sfx, volume: Float = 0.8f, rate: Float = 1f)
    /** Abspielposition der Musik in Sekunden – oder null, wenn gerade keine Musik läuft. */
    fun musicPositionSeconds(): Float?
    /** Musik von vorn beginnen (beim Start jeder Runde, damit Takt und Hindernisse zusammenpassen). */
    fun restartMusic()
    /** Wechselt die Hintergrundmusik (oder null = Stille). */
    fun music(track: Synth.Track?)
    fun onPause()
    fun onResume()
    fun release()
}

/** Erhöhen, wenn sich die Klänge im Synth ändern, damit alte Dateien im Cache ersetzt werden. */
const val AUDIO_VERSION = 4

@Composable
expect fun rememberPrefs(name: String): Prefs

/** Sound-Engine der Plattform – oder null (abgeschaltet oder nicht verfügbar). */
@Composable
expect fun rememberGameSound(enabled: Boolean): GameSound?

/** Test-Build: alle Welten frei wählbar. */
@Composable
expect fun isDebugBuild(): Boolean

/** Zurück-Taste (nur Android; das iPhone hat keine). */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

/** Heutiges Datum als "TT.MM.JJ" (für die Highscore-Tabelle). */
expect fun todayString(): String
