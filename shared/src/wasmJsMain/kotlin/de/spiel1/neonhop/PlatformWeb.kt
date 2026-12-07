package de.spiel1.neonhop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.browser.localStorage
import kotlinx.browser.window

/** Browser-Speicher (localStorage) – bleibt auf dem Gerät erhalten, auch als Home-Bildschirm-App. */
private class WebPrefs(private val prefix: String) : Prefs {
    private fun k(key: String) = "${prefix}_$key"
    private fun raw(key: String): String? = runCatching { localStorage.getItem(k(key)) }.getOrNull()
    override fun getInt(key: String, default: Int) = raw(key)?.toIntOrNull() ?: default
    override fun getFloat(key: String, default: Float) = raw(key)?.toFloatOrNull() ?: default
    override fun getBoolean(key: String, default: Boolean) = raw(key)?.toBooleanStrictOrNull() ?: default
    override fun getString(key: String, default: String?): String? = raw(key) ?: default
    override fun edit(): PrefsEditor = Editor()

    private inner class Editor : PrefsEditor {
        private fun put(key: String, value: String?) = apply {
            runCatching { if (value == null) localStorage.removeItem(k(key)) else localStorage.setItem(k(key), value) }
        }
        override fun putInt(key: String, value: Int) = put(key, value.toString())
        override fun putFloat(key: String, value: Float) = put(key, value.toString())
        override fun putBoolean(key: String, value: Boolean) = put(key, value.toString())
        override fun putString(key: String, value: String?) = put(key, value)
        override fun apply() = Unit
    }
}

@Composable
actual fun rememberPrefs(name: String): Prefs = remember { WebPrefs(name) }

@Composable
actual fun rememberGameSound(enabled: Boolean): GameSound? =
    remember { if (enabled) runCatching { WebSound() }.getOrNull() else null }

/** Mit "?alle" in der Adresse sind alle Welten frei (zum Testen). */
@Composable
actual fun isDebugBuild(): Boolean = window.location.search.contains("alle")

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = Unit

private fun pad2(n: Int) = if (n < 10) "0$n" else "$n"

actual fun todayString(): String {
    val d = jsToday()
    return "${pad2(d[0])}.${pad2(d[1])}.${pad2(d[2] % 100)}"
}

private fun jsDay(): Int = js("new Date().getDate()")
private fun jsMonth(): Int = js("new Date().getMonth() + 1")
private fun jsYear(): Int = js("new Date().getFullYear()")
private fun jsToday() = intArrayOf(jsDay(), jsMonth(), jsYear())
