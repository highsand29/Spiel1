package de.spiel1.neonhop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSUserDefaults
import kotlin.experimental.ExperimentalNativeApi

private class IosPrefs(private val prefix: String) : Prefs {
    private val d = NSUserDefaults.standardUserDefaults
    private fun k(key: String) = "${prefix}_$key"
    private fun has(key: String) = d.objectForKey(k(key)) != null
    override fun getInt(key: String, default: Int) = if (has(key)) d.integerForKey(k(key)).toInt() else default
    override fun getFloat(key: String, default: Float) = if (has(key)) d.floatForKey(k(key)) else default
    override fun getBoolean(key: String, default: Boolean) = if (has(key)) d.boolForKey(k(key)) else default
    override fun getString(key: String, default: String?): String? = d.stringForKey(k(key)) ?: default
    override fun edit(): PrefsEditor = Editor()

    private inner class Editor : PrefsEditor {
        override fun putInt(key: String, value: Int) = apply { d.setInteger(value.toLong(), k(key)) }
        override fun putFloat(key: String, value: Float) = apply { d.setFloat(value, k(key)) }
        override fun putBoolean(key: String, value: Boolean) = apply { d.setBool(value, k(key)) }
        override fun putString(key: String, value: String?) = apply {
            if (value == null) d.removeObjectForKey(k(key)) else d.setObject(value, k(key))
        }
        override fun apply() = Unit // NSUserDefaults speichert selbst
    }
}

@Composable
actual fun rememberPrefs(name: String): Prefs = remember { IosPrefs(name) }

@Composable
actual fun rememberGameSound(enabled: Boolean): GameSound? =
    remember { if (enabled) runCatching { IosSound() }.getOrNull() else null }

@OptIn(ExperimentalNativeApi::class)
@Composable
actual fun isDebugBuild(): Boolean = Platform.isDebugBinary

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = Unit

actual fun todayString(): String {
    val f = NSDateFormatter()
    f.dateFormat = "dd.MM.yy"
    return f.stringFromDate(NSDate())
}
