package net.laohuangmc.aiapi.i18n

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import net.laohuangmc.aiapi.R
import java.util.Locale

/**
 * 应用内语言管理。
 *
 * 语言偏好保存在 SharedPreferences，切换后在 Activity 重建时通过
 * attachBaseContext 应用新的 Configuration，从而让所有资源重新解析。
 */
object LanguageManager {

    private const val PREFS_NAME = "aiapi_settings"
    private const val KEY_LANGUAGE = "app_language"

    /** 可选语言。tag 为空代表跟随系统。 */
    enum class Option(val tag: String) {
        FOLLOW_SYSTEM(""),
        CHINESE("zh-CN"),
        ENGLISH("en")
    }

    private var prefs: SharedPreferences? = null
    private val _current = MutableStateFlow(Option.FOLLOW_SYSTEM)
    val current: StateFlow<Option> = _current.asStateFlow()

    fun init(context: Context) {
        val p = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = p
        val saved = p.getString(KEY_LANGUAGE, "") ?: ""
        _current.value = Option.entries.firstOrNull { it.tag == saved } ?: Option.FOLLOW_SYSTEM
    }

    fun labelResOf(option: Option): Int = when (option) {
        Option.FOLLOW_SYSTEM -> R.string.language_follow_system
        Option.CHINESE -> R.string.language_chinese
        Option.ENGLISH -> R.string.language_english
    }

    /**
     * 切换语言并持久化。
     * 同时更新 AppCompat 的应用级语言（供系统设置页镜像），
     * 调用方需 recreate() Activity 或让 Compose 重新加载资源。
     */
    fun setLanguage(context: Context, option: Option) {
        prefs?.edit()?.putString(KEY_LANGUAGE, option.tag)?.apply()
        _current.value = option
        val locales = if (option.tag.isEmpty()) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(option.tag)
        }
        runCatching { AppCompatDelegate.setApplicationLocales(locales) }
    }

    /**
     * 为 Context 应用当前语言配置。
     * 在 Activity.attachBaseContext 中调用。
     */
    fun wrap(context: Context): Context {
        val tag = _current.value.tag
        if (tag.isEmpty()) return context
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration).apply {
            setLocale(locale)
            setLocales(LocaleList(locale))
        }
        return context.createConfigurationContext(config)
    }
}
