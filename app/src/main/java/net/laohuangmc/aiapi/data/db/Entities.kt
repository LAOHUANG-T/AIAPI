package net.laohuangmc.aiapi.data.db

/**
 * 一个已配置的 AI 端点：提供商 + 密钥 + 模型。
 * 用户可以配置多个，实现"多 AI"共存与切换。
 */
data class ProviderEntity(
    val id: Long = 0,
    val name: String,
    val type: String,
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val models: String = "",
    val temperature: Float = 0.7f,
    val maxTokens: Int = 2048,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 会话。
 */
data class SessionEntity(
    val id: Long = 0,
    val title: String,
    val providerId: Long,
    val model: String,
    val mode: String,
    val systemPrompt: String,
    /** 工作区权限档位：STRICT / WORKSPACE_WRITE / FULL */
    val permissionLevel: String = "STRICT",
    /** SAF 工作目录 URI，未设置时为 null */
    val workspaceUri: String? = null,
    /** 是否启用联网搜索 */
    val searchEnabled: Boolean = false,
    val pinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 单条消息。
 */
data class MessageEntity(
    val id: Long = 0,
    val sessionId: Long,
    /** user / assistant / system / tool */
    val role: String,
    val content: String,
    /** 思考过程（推理模型的思维链），与正文分开存储 */
    val reasoning: String = "",
    /** 本轮工具调用记录，JSON 数组 */
    val toolCalls: String = "[]",
    /** 附件元数据，JSON 数组 */
    val attachments: String = "[]",
    val createdAt: Long = System.currentTimeMillis(),
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val latencyMs: Long = 0,
    val error: Boolean = false
)

/**
 * 联网搜索配置。
 */
data class SearchConfigEntity(
    val id: Long = 0,
    val name: String,
    /** BRAVE / SEARXNG */
    val provider: String,
    val endpoint: String,
    val apiKey: String = "",
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 调用日志，用于生成详细报告。
 */
data class LogEntity(
    val id: Long = 0,
    val sessionId: Long,
    val providerName: String,
    val providerType: String,
    val model: String,
    val mode: String,
    val requestPreview: String,
    val responsePreview: String,
    val promptTokens: Int,
    val completionTokens: Int,
    val latencyMs: Long,
    /** SUCCESS / ERROR / STREAM_CANCEL */
    val status: String,
    val errorMessage: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 可复用的系统提示词模板。
 */
data class PromptTemplateEntity(
    val id: Long = 0,
    val name: String,
    val content: String,
    val mode: String = "CHAT",
    val builtIn: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
