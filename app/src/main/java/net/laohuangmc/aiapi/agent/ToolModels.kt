package net.laohuangmc.aiapi.agent

import kotlinx.serialization.json.JsonObject
import net.laohuangmc.aiapi.workspace.ToolRisk

/**
 * 工具的 JSON Schema 参数定义。
 *
 * 保持精简：只支持 OpenAI / Anthropic function calling 用得到的子集。
 */
data class ToolParameter(
    val name: String,
    val type: String, // "string" | "number" | "boolean" | "integer"
    val description: String,
    val required: Boolean = true,
    val enumValues: List<String>? = null
)

/**
 * 一个可被模型调用的工具定义。
 */
data class ToolDefinition(
    /** 工具名，模型调用时使用，需全局唯一且符合 [a-zA-Z0-9_-]{1,64} */
    val name: String,
    /** 给模型看的说明，直接影响调用准确率 */
    val description: String,
    /** 参数列表 */
    val parameters: List<ToolParameter>,
    /** 风险类别，决定权限策略 */
    val risk: ToolRisk
)

/**
 * 模型发起的一次工具调用。
 */
data class ToolCall(
    /** 调用 ID，回传结果时需要 */
    val id: String,
    val name: String,
    /** 原始 JSON 参数串 */
    val argumentsJson: String
) {
    fun arguments(): JsonObject = runCatching {
        net.laohuangmc.aiapi.network.json.parseToJsonElement(argumentsJson) as JsonObject
    }.getOrElse { JsonObject(emptyMap()) }
}

/**
 * 工具执行结果。
 */
data class ToolResult(
    val callId: String,
    val toolName: String,
    val success: Boolean,
    /** 回传给模型的文本 */
    val output: String,
    /** 界面展示用的简短摘要 */
    val summary: String,
    val durationMs: Long,
    /** 是否需要用户确认后被拒绝 */
    val denied: Boolean = false
) {
    /** 记录到数据库的精简形式。 */
    fun toRecord(): ToolCallRecord = ToolCallRecord(
        name = toolName,
        summary = summary,
        success = success,
        durationMs = durationMs,
        denied = denied,
        output = output.take(600)
    )
}

/**
 * 持久化到 MessageEntity.toolCalls 的记录。
 */
@kotlinx.serialization.Serializable
data class ToolCallRecord(
    val name: String,
    val summary: String,
    val success: Boolean,
    val durationMs: Long,
    val denied: Boolean = false,
    val output: String = ""
)

/**
 * 工具执行上下文。
 */
data class ToolContext(
    val workspaceUri: String?,
    val permissionLevel: net.laohuangmc.aiapi.workspace.PermissionLevel,
    val workspaceManager: net.laohuangmc.aiapi.workspace.WorkspaceManager,
    val capabilityManager: net.laohuangmc.aiapi.capability.CapabilityManager,
    /** 搜索服务，仅在启用搜索时非空 */
    val searchService: net.laohuangmc.aiapi.search.SearchService? = null,
    /** 当前生效的搜索配置，未配置时为空 */
    val searchConfig: net.laohuangmc.aiapi.data.db.SearchConfigEntity? = null
)

/**
 * 工具执行体。
 */
fun interface ToolHandler {
    suspend fun execute(call: ToolCall, context: ToolContext): ToolResult
}

/**
 * 已注册的工具 = 定义 + 实现。
 */
data class RegisteredTool(
    val definition: ToolDefinition,
    val handler: ToolHandler
)
