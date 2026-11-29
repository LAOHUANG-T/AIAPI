package net.laohuangmc.aiapi.agent

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import net.laohuangmc.aiapi.network.AiClient
import net.laohuangmc.aiapi.network.AiMessage
import net.laohuangmc.aiapi.network.AiRequest
import net.laohuangmc.aiapi.network.DeltaKind
import net.laohuangmc.aiapi.network.StreamEvent

/**
 * OpenAI / OpenAI 兼容端点的工具调用协议。
 *
 * 工具定义采用 function 包装形式，每个工具包含 name、description 与 JSON Schema parameters。
 */
object OpenAiToolProtocol : ToolCallProtocol {

    override fun buildToolPayload(tools: List<RegisteredTool>): Any? {
        if (tools.isEmpty()) return null
        return buildJsonArray {
            tools.forEach { tool ->
                add(
                    buildJsonObject {
                        put("type", "function")
                        put(
                            "function",
                            buildJsonObject {
                                put("name", tool.definition.name)
                                put("description", tool.definition.description)
                                put("parameters", buildParameters(tool.definition.parameters))
                            }
                        )
                    }
                )
            }
        }.toString()
    }

    private fun buildParameters(params: List<ToolParameter>): JsonObject = buildJsonObject {
        put("type", "object")
        put(
            "properties",
            buildJsonObject {
                params.forEach { p ->
                    put(
                        p.name,
                        buildJsonObject {
                            put("type", p.type)
                            put("description", p.description)
                            p.enumValues?.let { values ->
                                put("enum", buildJsonArray {
                                    values.forEach { add(JsonPrimitive(it)) }
                                })
                            }
                        }
                    )
                }
            }
        )
        val required = params.filter { it.required }.map { it.name }
        if (required.isNotEmpty()) {
            put("required", buildJsonArray { required.forEach { add(JsonPrimitive(it)) } })
        }
    }

    override suspend fun executeTurn(
        client: AiClient,
        request: AiRequest,
        toolPayload: Any?,
        onContentDelta: suspend (String) -> Unit,
        onReasoningDelta: suspend (String) -> Unit
    ): TurnResult {
        val req = request.copy(toolsJson = toolPayload as? String)
        val calls = mutableListOf<ToolCall>()
        var promptTokens = 0
        var completionTokens = 0

        client.stream(req).collect { event ->
            when (event) {
                is StreamEvent.Delta -> {
                    if (event.kind == DeltaKind.REASONING) {
                        onReasoningDelta(event.text)
                    } else {
                        onContentDelta(event.text)
                    }
                }

                is StreamEvent.ToolCallReady -> calls += ToolCall(
                    id = event.id,
                    name = event.name,
                    argumentsJson = event.argumentsJson
                )

                is StreamEvent.Usage -> {
                    if (event.promptTokens > 0) promptTokens = event.promptTokens
                    if (event.completionTokens > 0) completionTokens = event.completionTokens
                }

                StreamEvent.Completed -> Unit
            }
        }

        val assistantPayload: JsonArray? = if (calls.isEmpty()) {
            null
        } else {
            buildJsonArray {
                calls.forEach { call ->
                    add(
                        buildJsonObject {
                            put("id", call.id)
                            put("type", "function")
                            put(
                                "function",
                                buildJsonObject {
                                    put("name", call.name)
                                    put("arguments", call.argumentsJson)
                                }
                            )
                        }
                    )
                }
            }
        }

        return TurnResult(
            toolCalls = calls,
            promptTokens = promptTokens,
            completionTokens = completionTokens,
            rawAssistantPayload = assistantPayload?.toString()
        )
    }

    override fun assistantToolCallMessage(turn: TurnResult): AiMessage =
        AiMessage(
            role = "assistant",
            content = "",
            toolCallsJson = turn.rawAssistantPayload as? String
        )

    override fun toolResultMessages(results: List<ToolResult>): List<AiMessage> =
        results.map { r ->
            AiMessage(
                role = "tool",
                content = if (r.success) r.output else "ERROR: ${r.output}",
                toolCallId = r.callId
            )
        }
}
