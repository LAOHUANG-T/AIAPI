package net.laohuangmc.aiapi.agent

import net.laohuangmc.aiapi.data.db.SearchConfigEntity
import net.laohuangmc.aiapi.network.AiClient
import net.laohuangmc.aiapi.network.AiMessage
import net.laohuangmc.aiapi.network.AiRequest
import net.laohuangmc.aiapi.network.ProviderKind
import net.laohuangmc.aiapi.network.StreamEvent
import net.laohuangmc.aiapi.workspace.PermissionLevel
import java.util.UUID

/**
 * Agent 循环的单个轮次产出。
 */
sealed interface AgentEvent {
    /** 正文增量。 */
    data class ContentDelta(val text: String) : AgentEvent

    /** 思考增量。 */
    data class ReasoningDelta(val text: String) : AgentEvent

    /** 即将发起一批工具调用（用于 UI 提示）。 */
    data class ToolCallsStarted(val names: List<String>) : AgentEvent

    /** 单个工具执行完成。 */
    data class ToolFinished(val result: ToolResult) : AgentEvent

    /** 一轮模型响应的 token 用量。 */
    data class Usage(val promptTokens: Int, val completionTokens: Int) : AgentEvent

    /** 最终完成。 */
    data class Done(
        val content: String,
        val reasoning: String,
        val toolRecords: List<ToolCallRecord>,
        val promptTokens: Int,
        val completionTokens: Int,
        val rounds: Int
    ) : AgentEvent

    /** 失败。 */
    data class Failed(val message: String) : AgentEvent
}

/**
 * 一次 agent 执行的配置。
 */
data class AgentRunConfig(
    val providerKind: ProviderKind,
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val systemPrompt: String,
    val temperature: Float,
    val maxTokens: Int,
    val permissionLevel: PermissionLevel,
    val searchEnabled: Boolean,
    val workspaceUri: String?,
    val searchConfig: SearchConfigEntity?,
    /** 最大工具调用轮数，防止死循环 */
    val maxRounds: Int = MAX_ROUNDS
) {
    companion object {
        const val MAX_ROUNDS = 8
    }
}

/**
 * 工具调用循环的参数化结果。
 *
 * 说明：本类只负责「编排」，不直接依赖具体 provider 协议。
 * 由于不同厂商的 tool calling 报文差异较大（OpenAI 的 `tools`/`tool_calls`
 * 与 Anthropic 的 `tools`/`tool_use`/`tool_result` 结构不同），
 * 具体请求构建与响应解析由 [ToolCallProtocol] 实现提供。
 */
class AgentLoop(
    private val client: AiClient,
    private val registry: ToolRegistry,
    private val executor: ToolExecutor,
    private val protocol: ToolCallProtocol
) {

    /**
     * 执行一次完整的 agent 循环。
     *
     * @param history 对话历史（不含本次用户输入）
     * @param userInput 本次用户输入
     * @param context 工具执行上下文
     * @param config 运行配置
     * @param emit 事件回调
     */
    suspend fun run(
        history: List<AiMessage>,
        userInput: String,
        context: ToolContext,
        config: AgentRunConfig,
        emit: suspend (AgentEvent) -> Unit
    ) {
        val availableTools = registry.availableFor(config.permissionLevel, config.searchEnabled)
        val messages = history.toMutableList()
        messages += AiMessage("user", userInput)

        val allToolRecords = mutableListOf<ToolCallRecord>()
        val contentBuilder = StringBuilder()
        val reasoningBuilder = StringBuilder()
        var totalPrompt = 0
        var totalCompletion = 0
        var round = 0

        try {
            while (round < config.maxRounds) {
                round++

                val request = AiRequest(
                    providerType = config.providerKind,
                    baseUrl = config.baseUrl,
                    apiKey = config.apiKey,
                    model = config.model,
                    systemPrompt = config.systemPrompt,
                    messages = messages,
                    temperature = config.temperature,
                    maxTokens = config.maxTokens,
                    stream = true
                )

                // 构建带工具定义的请求
                val toolPayload = protocol.buildToolPayload(availableTools)
                val turnResult = protocol.executeTurn(
                    client = client,
                    request = request,
                    toolPayload = toolPayload,
                    onContentDelta = { text ->
                        contentBuilder.append(text)
                        emit(AgentEvent.ContentDelta(text))
                    },
                    onReasoningDelta = { text ->
                        reasoningBuilder.append(text)
                        emit(AgentEvent.ReasoningDelta(text))
                    }
                )

                totalPrompt += turnResult.promptTokens
                totalCompletion += turnResult.completionTokens
                if (turnResult.promptTokens > 0 || turnResult.completionTokens > 0) {
                    emit(AgentEvent.Usage(turnResult.promptTokens, turnResult.completionTokens))
                }

                val calls = turnResult.toolCalls
                if (calls.isEmpty()) {
                    // 无更多工具调用，循环结束
                    break
                }

                emit(AgentEvent.ToolCallsStarted(calls.map { it.name }))

                // 把模型这轮的工具调用请求写回上下文
                messages += protocol.assistantToolCallMessage(turnResult)

                val results = executor.executeAll(calls, context) { result ->
                    allToolRecords += result.toRecord()
                }
                results.forEach { emit(AgentEvent.ToolFinished(it)) }

                // 把工具结果写回上下文
                messages += protocol.toolResultMessages(results)
            }

            emit(
                AgentEvent.Done(
                    content = contentBuilder.toString(),
                    reasoning = reasoningBuilder.toString(),
                    toolRecords = allToolRecords,
                    promptTokens = totalPrompt,
                    completionTokens = totalCompletion,
                    rounds = round
                )
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            emit(AgentEvent.Failed(e.message ?: e::class.simpleName ?: "Unknown error"))
        }
    }

    companion object {
        fun newCallId(): String = "call_" + UUID.randomUUID().toString().take(8)
    }
}

/**
 * 一轮模型调用的结果。
 */
data class TurnResult(
    val toolCalls: List<ToolCall>,
    val promptTokens: Int,
    val completionTokens: Int,
    /** 原始响应体中用于回传给下一轮的结构，由协议自行解释 */
    val rawAssistantPayload: Any? = null
)

/**
 * 厂商协议适配接口。
 *
 * OpenAI 与 Anthropic 的工具调用报文结构不同，由各自实现处理。
 */
interface ToolCallProtocol {
    /** 构建请求体中的工具定义部分。 */
    fun buildToolPayload(tools: List<RegisteredTool>): Any?

    /** 执行一轮请求，收集流式增量与工具调用。 */
    suspend fun executeTurn(
        client: AiClient,
        request: AiRequest,
        toolPayload: Any?,
        onContentDelta: suspend (String) -> Unit,
        onReasoningDelta: suspend (String) -> Unit
    ): TurnResult

    /** 把模型发起的工具调用写回上下文。 */
    fun assistantToolCallMessage(turn: TurnResult): AiMessage

    /** 把工具执行结果写回上下文。 */
    fun toolResultMessages(results: List<ToolResult>): List<AiMessage>
}

