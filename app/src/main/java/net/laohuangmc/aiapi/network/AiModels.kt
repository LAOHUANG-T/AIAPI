package net.laohuangmc.aiapi.network

/**
 * 供网络层使用的消息结构（与持久化实体解耦）。
 *
 * @param toolCallsJson 当 role=assistant 且模型发起了工具调用时，存放原始 tool_calls JSON 数组
 * @param toolCallId 当 role=tool 时，指向对应的工具调用 ID
 */
data class AiMessage(
    val role: String,
    val content: String,
    val toolCallsJson: String? = null,
    val toolCallId: String? = null
)

/**
 * 一次补全请求。
 */
data class AiRequest(
    val providerType: ProviderKind,
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val systemPrompt: String,
    val messages: List<AiMessage>,
    val temperature: Float,
    val maxTokens: Int,
    val stream: Boolean = true,
    /** 工具定义列表（已序列化为各厂商所需的 JSON），为空表示不启用工具 */
    val toolsJson: String? = null
)

/**
 * 增量文本的来源。
 */
enum class DeltaKind {
    /** 正文内容 */
    CONTENT,

    /** 思考过程（推理模型的 reasoning / thinking） */
    REASONING
}

/**
 * 流式回调事件。
 */
sealed interface StreamEvent {
    data class Delta(
        val text: String,
        val kind: DeltaKind = DeltaKind.CONTENT
    ) : StreamEvent

    /**
     * 一个完整的工具调用。
     * 流式协议里工具参数是分片到达的，解析器会聚合完整后才发出此事件。
     */
    data class ToolCallReady(
        val id: String,
        val name: String,
        val argumentsJson: String
    ) : StreamEvent

    data class Usage(val promptTokens: Int, val completionTokens: Int) : StreamEvent
    data object Completed : StreamEvent
}

/**
 * 网络层统一异常。
 */
class AiApiException(message: String, val code: Int = -1) : Exception(message)
