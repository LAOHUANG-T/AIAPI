package net.laohuangmc.aiapi.network

/**
 * 供网络层使用的消息结构（与持久化实体解耦）。
 */
data class AiMessage(val role: String, val content: String)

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
    val stream: Boolean = true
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

    data class Usage(val promptTokens: Int, val completionTokens: Int) : StreamEvent
    data object Completed : StreamEvent
}

/**
 * 网络层统一异常。
 */
class AiApiException(message: String, val code: Int = -1) : Exception(message)
