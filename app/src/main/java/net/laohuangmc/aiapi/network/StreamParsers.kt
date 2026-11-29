package net.laohuangmc.aiapi.network

import kotlinx.serialization.json.JsonObject

/**
 * 提供商类型（网络层视角）。
 */
enum class ProviderKind { OPENAI, ANTHROPIC, OPENAI_COMPATIBLE }

/**
 * 把单个 SSE 事件解析为统一的 StreamEvent。
 *
 * 工具调用的参数在流式协议中是**分片到达**的，因此解析器需要维护内部状态，
 * 在流结束时把聚合完整的工具调用发出。
 */
interface StreamParser {
    /** 解析单个事件。 */
    fun parse(event: JsonObject): StreamEvent?

    /** 流结束时调用，用于吐出尚未发出的聚合结果。 */
    fun finish(): List<StreamEvent> = emptyList()
}

/**
 * OpenAI Chat Completions 流式格式。
 *
 * 正文：
 *   { "choices": [{ "delta": { "content": "..." } }] }
 * 思考：
 *   { "choices": [{ "delta": { "reasoning_content": "..." } }] }
 * 工具调用（分片）：
 *   { "choices": [{ "delta": { "tool_calls": [
 *       { "index": 0, "id": "call_abc", "function": { "name": "read_file", "arguments": "{\"pa" } }
 *   ] } }] }
 */
class OpenAiParser : StreamParser {

    /** 按 index 聚合工具调用分片。 */
    private val pendingCalls = linkedMapOf<Int, PendingToolCall>()

    private data class PendingToolCall(
        var id: String = "",
        var name: String = "",
        val arguments: StringBuilder = StringBuilder()
    )

    override fun parse(event: JsonObject): StreamEvent? {
        event.obj("usage")?.let { u ->
            val p = u.int("prompt_tokens") ?: 0
            val c = u.int("completion_tokens") ?: 0
            if (p > 0 || c > 0) {
                return StreamEvent.Usage(p, c)
            }
        }

        val choice = event.arr("choices")?.firstElement() ?: return null
        val delta = choice.obj("delta") ?: return null

        // 优先处理工具调用分片
        delta.arr("tool_calls")?.forEach { tc ->
            val index = tc.int("index") ?: 0
            val pending = pendingCalls.getOrPut(index) { PendingToolCall() }
            tc.str("id")?.takeIf { it.isNotBlank() }?.let { pending.id = it }
            val fn = tc.obj("function")
            fn.str("name")?.takeIf { it.isNotBlank() }?.let { pending.name = it }
            fn.str("arguments")?.let { pending.arguments.append(it) }
        }

        // 正文
        val content = delta.str("content")
        if (!content.isNullOrEmpty()) {
            return StreamEvent.Delta(content, DeltaKind.CONTENT)
        }

        // 思考
        val reasoning = delta.str("reasoning_content")
            ?: delta.str("reasoning")
            ?: delta.str("thinking")
        if (!reasoning.isNullOrEmpty()) {
            return StreamEvent.Delta(reasoning, DeltaKind.REASONING)
        }

        return null
    }

    override fun finish(): List<StreamEvent> =
        pendingCalls.values.mapNotNull { call ->
            if (call.name.isBlank()) {
                null
            } else {
                StreamEvent.ToolCallReady(
                    id = call.id.ifBlank { "call_${call.name}_${System.nanoTime()}" },
                    name = call.name,
                    argumentsJson = call.arguments.toString().ifBlank { "{}" }
                )
            }
        }.also { pendingCalls.clear() }
}

/**
 * Anthropic Messages 流式格式。
 *
 * - message_start: input_tokens
 * - content_block_start: 声明块类型（text / thinking / tool_use）
 * - content_block_delta:
 *     · text_delta      → text
 *     · thinking_delta  → thinking
 *     · input_json_delta→ partial_json（工具参数分片）
 * - content_block_stop: 标记一个块结束
 * - message_delta: output_tokens
 */
class AnthropicParser : StreamParser {
    private var inputTokens = 0

    /** 当前工具调用块。 */
    private var currentToolId: String? = null
    private var currentToolName: String? = null
    private val currentToolArgs = StringBuilder()

    override fun parse(event: JsonObject): StreamEvent? {
        val type = event.str("type") ?: return null
        return when (type) {
            "message_start" -> {
                inputTokens = event.obj("message")?.obj("usage")?.int("input_tokens") ?: 0
                null
            }

            "content_block_start" -> {
                val block = event.obj("content_block")
                if (block?.str("type") == "tool_use") {
                    currentToolId = block.str("id")
                    currentToolName = block.str("name")
                    currentToolArgs.clear()
                    // 有些实现会在这里给出初始 input
                    block.obj("input")?.let { input ->
                        val text = input.toString()
                        if (text != "{}" && text.isNotBlank()) {
                            currentToolArgs.append(text)
                        }
                    }
                }
                null
            }

            "content_block_delta" -> {
                val delta = event.obj("delta") ?: return null
                when (delta.str("type")) {
                    "thinking_delta" -> delta.str("thinking")
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { StreamEvent.Delta(it, DeltaKind.REASONING) }

                    "input_json_delta" -> {
                        delta.str("partial_json")?.let { currentToolArgs.append(it) }
                        null
                    }

                    else -> delta.str("text")
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { StreamEvent.Delta(it, DeltaKind.CONTENT) }
                }
            }

            "content_block_stop" -> {
                val name = currentToolName
                if (name != null) {
                    val ready = StreamEvent.ToolCallReady(
                        id = currentToolId ?: "tool_${System.nanoTime()}",
                        name = name,
                        argumentsJson = currentToolArgs.toString().ifBlank { "{}" }
                    )
                    currentToolId = null
                    currentToolName = null
                    currentToolArgs.clear()
                    return ready
                }
                null
            }

            "message_delta" -> {
                val out = event.obj("usage")?.int("output_tokens") ?: 0
                if (out > 0 || inputTokens > 0) {
                    StreamEvent.Usage(inputTokens, out)
                } else {
                    null
                }
            }

            else -> null
        }
    }
}
