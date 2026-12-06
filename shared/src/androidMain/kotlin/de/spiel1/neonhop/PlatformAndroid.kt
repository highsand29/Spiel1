package de.spiel1.neonhop

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private class AndroidPrefs(private val p: SharedPreferences) : Prefs {
    override fun getInt(key: String, default: Int) = p.getInt(key, default)
    override fun getFloat(key: String, default: Float) = p.getFloat(key, default)
    override fun getBoolean(key: String, default: Boolean) = p.getBoolean(key, default)
    override fun getString(key: String, default: String?): String? = p.getString(key, default)
    override fun edit(): PrefsEditor = Editor(p.edit())

    private class Editor(private val e: SharedPreferences.Editor) : PrefsEditor {
        override fun putInt(key: String, value: Int) = apply { e.putInt(key, value) }
        override fun putFloat(key: String, value: Float) = apply { e.putFloat(key, value) }
        override fun putBoolean(key: String, value: Boolean) = apply { e.putBoolean(key, value) }
        override fun putString(key: String, value: String?) = apply { e.putString(key, value) }
        override fun apply() = e.apply()
    }
}

@Composable
actual fun rememberPrefs(name: String): Prefs {
    val context = LocalContext.current
    return remember { AndroidPrefs(context.getSharedPreferences(name, Context.MODE_PRIVATE)) }
}

@Composable
actual fun rememberGameSound(enabled: Boolean): GameSound? {
    val context = LocalContext.current
    return remember { if (enabled) runCatching { SoundEngine(context) }.getOrNull() else null }
}

@Composable
actual fun isDebugBuild(): Boolean =
    (LocalContext.current.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = BackHandler(enabled, onBack)

actual fun todayString(): String = LocalDate.now().format(DateTimeFormatter.ofPattern("dd.MM.yy"))
