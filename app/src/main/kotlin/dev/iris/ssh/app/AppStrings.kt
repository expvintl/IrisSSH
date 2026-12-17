package dev.iris.ssh.app

import android.content.Context
import androidx.annotation.StringRes

/**
 * 非 Composable 代码（ViewModel / SessionManager / SshGateway 等）使用的字符串入口。
 *
 * 语言设置变化后需调用 [setLanguage] 更新本地化 Context，Activity 重建后
 * Composable 内的 stringResource 会读取新的配置。
 */
object AppStrings {
    private var appContext: Context? = null
    private var localizedContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        applyTag(AppLocale.selectedTag(context))
    }

    fun setLanguage(tag: String) {
        applyTag(tag)
    }

    private fun applyTag(tag: String) {
        val context = appContext ?: return
        localizedContext = if (tag == AppLocale.SYSTEM) context else AppLocale.wrap(context, tag)
    }

    fun get(@StringRes id: Int): String =
        (localizedContext ?: appContext)?.getString(id) ?: ""

    fun get(@StringRes id: Int, vararg args: Any): String =
        (localizedContext ?: appContext)?.getString(id, *args) ?: ""
}
