package net.laohuangmc.aiapi.data.model

import androidx.annotation.StringRes
import net.laohuangmc.aiapi.R

/**
 * 支持的 AI 服务提供商类型。
 */
enum class ProviderType(
    val displayName: String,
    val defaultBaseUrl: String,
    @StringRes val compatibleDisplayNameRes: Int = 0
) {
    OPENAI("OpenAI", "https://api.openai.com/v1"),
    ANTHROPIC("Anthropic", "https://api.anthropic.com/v1"),
    OPENAI_COMPATIBLE(
        "OpenAI Compatible",
        "https://api.openai.com/v1",
        R.string.provider_openai_compatible
    );

    companion object {
        fun fromName(name: String): ProviderType =
            entries.firstOrNull { it.name == name } ?: OPENAI
    }
}

/**
 * 工作模式下的权限级别。
 */
enum class WorkModeLevel(
    @StringRes val displayNameRes: Int,
    @StringRes val descriptionRes: Int
) {
    READ_ONLY(R.string.level_read_only, R.string.level_read_only_desc),
    ASSISTED(R.string.level_assisted, R.string.level_assisted_desc),
    AUTONOMOUS(R.string.level_autonomous, R.string.level_autonomous_desc)
}
