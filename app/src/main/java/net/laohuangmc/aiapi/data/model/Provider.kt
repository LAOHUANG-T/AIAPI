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


