package net.laohuangmc.aiapi.data.model

import androidx.annotation.StringRes
import net.laohuangmc.aiapi.R

/**
 * 用户的交互模式。
 */
enum class ChatMode(
    @StringRes val displayNameRes: Int,
    @StringRes val descriptionRes: Int
) {
    CHAT(R.string.mode_chat, R.string.mode_chat_desc),
    WORK(R.string.mode_work, R.string.mode_work_desc);

    companion object {
        fun fromName(name: String): ChatMode =
            entries.firstOrNull { it.name == name } ?: CHAT
    }
}
