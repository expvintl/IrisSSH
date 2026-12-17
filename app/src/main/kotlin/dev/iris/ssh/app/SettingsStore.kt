package dev.iris.ssh.app

import android.content.Context
import androidx.core.content.edit
import dev.iris.ssh.core.terminal.TerminalTypes
import dev.iris.ssh.feature.settings.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 非敏感偏好（主题、默认终端外观、查看凭据是否需锁屏验证）。 */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("iris_settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<AppSettings> = _state

    private fun read(): AppSettings = AppSettings(
        accentArgb = if (prefs.contains(KEY_ACCENT)) prefs.getInt(KEY_ACCENT, 0) else null,
        themeMode = prefs.getString(KEY_THEME, "system") ?: "system",
        defaultPaletteId = prefs.getString(KEY_PALETTE, "solarized-dark") ?: "solarized-dark",
        fontSizeSp = prefs.getFloat(KEY_FONT_SIZE, 13f),
        requireAuthForReveal = prefs.getBoolean(KEY_REQUIRE_AUTH, true),
        terminalFont = normalizeFont(prefs.getString(KEY_FONT, "jetbrains")),
        terminalType = TerminalTypes.normalize(prefs.getString(KEY_TERMINAL_TYPE, TerminalTypes.DEFAULT)),
        privacyMode = prefs.getBoolean(KEY_PRIVACY_MODE, false),
        keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true),
        language = prefs.getString(KEY_LANGUAGE, AppLocale.SYSTEM) ?: AppLocale.SYSTEM,
    )

    private fun normalizeFont(value: String?): String = when (value) {
        "ibmplex" -> "ibmplex"
        "jetbrains" -> "jetbrains"
        "cascadia" -> "cascadia"
        else -> "jetbrains" // 旧版本保存的 "system" 或未知值统一回退到内置字体
    }

    fun setAccent(argb: Int?) {
        prefs.edit { if (argb == null) remove(KEY_ACCENT) else putInt(KEY_ACCENT, argb) }
        _state.value = _state.value.copy(accentArgb = argb)
    }

    fun setThemeMode(mode: String) {
        prefs.edit { putString(KEY_THEME, mode) }
        _state.value = _state.value.copy(themeMode = mode)
    }

    fun setDefaultPalette(id: String) {
        prefs.edit { putString(KEY_PALETTE, id) }
        _state.value = _state.value.copy(defaultPaletteId = id)
    }

    fun setFontSize(sp: Float) {
        prefs.edit { putFloat(KEY_FONT_SIZE, sp) }
        _state.value = _state.value.copy(fontSizeSp = sp)
    }

    fun setTerminalFont(font: String) {
        prefs.edit { putString(KEY_FONT, font) }
        _state.value = _state.value.copy(terminalFont = font)
    }

    fun setTerminalType(type: String) {
        val normalized = TerminalTypes.normalize(type)
        prefs.edit { putString(KEY_TERMINAL_TYPE, normalized) }
        _state.value = _state.value.copy(terminalType = normalized)
    }

    fun setRequireAuthForReveal(required: Boolean) {
        prefs.edit { putBoolean(KEY_REQUIRE_AUTH, required) }
        _state.value = _state.value.copy(requireAuthForReveal = required)
    }

    fun setPrivacyMode(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_PRIVACY_MODE, enabled) }
        _state.value = _state.value.copy(privacyMode = enabled)
    }

    fun setKeepScreenOn(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_KEEP_SCREEN_ON, enabled) }
        _state.value = _state.value.copy(keepScreenOn = enabled)
    }

    fun setLanguage(tag: String) {
        prefs.edit { putString(KEY_LANGUAGE, tag) }
        _state.value = _state.value.copy(language = tag)
    }

    private companion object {
        const val KEY_ACCENT = "accent_argb"
        const val KEY_THEME = "theme_mode"
        const val KEY_PALETTE = "default_palette"
        const val KEY_FONT_SIZE = "font_size_sp"
        const val KEY_REQUIRE_AUTH = "require_auth_for_reveal"
        const val KEY_FONT = "terminal_font"
        const val KEY_TERMINAL_TYPE = "terminal_type"
        const val KEY_PRIVACY_MODE = "privacy_mode"
        const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        const val KEY_LANGUAGE = "language"
    }
}
