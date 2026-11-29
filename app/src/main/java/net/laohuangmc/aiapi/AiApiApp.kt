package net.laohuangmc.aiapi

import android.app.Application
import net.laohuangmc.aiapi.agent.ToolExecutor
import net.laohuangmc.aiapi.agent.ToolRegistry
import net.laohuangmc.aiapi.attachment.AttachmentProcessor
import net.laohuangmc.aiapi.capability.CapabilityManager
import net.laohuangmc.aiapi.data.ChatRepository
import net.laohuangmc.aiapi.data.db.AppDatabase
import net.laohuangmc.aiapi.network.AiClient
import net.laohuangmc.aiapi.search.SearchService
import net.laohuangmc.aiapi.workspace.WorkspaceManager

/**
 * 应用级依赖容器。
 *
 * 所有重量级对象都用 lazy 延迟创建，确保 Application.onCreate 不阻塞冷启动
 * （当前冷启动约 1.06s，新增能力全部惰性初始化）。
 */
class AiApiApp : Application() {

    val database: AppDatabase by lazy { AppDatabase.get(this) }

    /** 工作区文件操作（SAF）。 */
    val workspaceManager: WorkspaceManager by lazy { WorkspaceManager(this) }

    /** Root / Shizuku 能力检测。 */
    val capabilityManager: CapabilityManager by lazy { CapabilityManager(this) }

    /** 联网搜索。 */
    val searchService: SearchService by lazy { SearchService() }

    /** 附件解析。 */
    val attachmentProcessor: AttachmentProcessor by lazy { AttachmentProcessor(this) }

    /** 工具注册表与执行器。 */
    val toolRegistry: ToolRegistry by lazy { ToolRegistry() }

    val toolExecutor: ToolExecutor by lazy { ToolExecutor(toolRegistry) }

    val repository: ChatRepository by lazy {
        ChatRepository(
            db = database,
            client = AiClient(),
            toolRegistry = toolRegistry,
            toolExecutor = toolExecutor,
            workspaceManager = workspaceManager,
            capabilityManager = capabilityManager,
            searchService = searchService
        )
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
