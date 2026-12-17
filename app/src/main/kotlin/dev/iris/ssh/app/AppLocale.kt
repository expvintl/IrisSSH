package dev.iris.ssh.app

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

/**
 * 应用内语言设置。
 *
 * - 默认跟随系统；用户可在设置页选择受支持的语言之一。
 * - 选择结果保存在 SharedPreferences，Activity 通过 [wrap] 覆盖 base context，
 *   从而让 Compose 的 stringResource 与系统控件都使用所选语言。
 */
object AppLocale {
    const val SYSTEM = "system"
    const val PREFS_NAME = "iris_settings"
    const val KEY_LANGUAGE = "language"

    data class Language(val tag: String, val nativeName: String)

    /** 不包含“跟随系统”的语言列表；标签与 values-* 资源目录一致。 */
    val LANGUAGES: List<Language> = listOf(
        Language("en", "English"),
        Language("zh-CN", "简体中文"),
        Language("zh-TW", "繁體中文"),
        Language("de", "Deutsch"),
        Language("ru", "Русский"),
        Language("fr", "Français"),
        Language("ja", "日本語"),
        Language("ko", "한국어"),
    )

    fun selectedTag(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, SYSTEM) ?: SYSTEM

    /** 按已保存的语言设置包装 Context；跟随系统时原样返回。 */
    fun wrap(base: Context): Context = wrap(base, selectedTag(base))

    /** 按指定语言标签包装 Context；标签为 [SYSTEM] 时原样返回。 */
    fun wrap(base: Context, tag: String): Context {
        if (tag == SYSTEM) {
            Locale.setDefault(base.resources.configuration.locales[0])
            return base
        }
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val configuration = Configuration(base.resources.configuration)
        configuration.setLocales(LocaleList(locale))
        return base.createConfigurationContext(configuration)
    }
}
