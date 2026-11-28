package net.laohuangmc.aiapi

import android.app.Application
import net.laohuangmc.aiapi.data.ChatRepository
import net.laohuangmc.aiapi.data.db.AppDatabase
import net.laohuangmc.aiapi.network.AiClient

/**
 * 简单的应用级依赖容器（避免引入 DI 框架）。
 *
 * 所有重量级对象都用 lazy 延迟创建，确保 Application.onCreate 不阻塞冷启动。
 * 数据库与网络客户端直到第一次真正使用（进入对话页）时才初始化。
 */
class AiApiApp : Application() {

    val database: AppDatabase by lazy { AppDatabase.get(this) }

    val repository: ChatRepository by lazy {
        ChatRepository(database, AiClient())
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: AiApiApp
            private set
    }
}
