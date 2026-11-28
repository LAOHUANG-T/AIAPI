package net.laohuangmc.aiapi.network

import kotlinx.serialization.json.JsonObject

/**
 * 提供商类型（网络层视角）。
 */
enum class ProviderKind { OPENAI, ANTHROPIC, OPENAI_COMPATIBLE }

/**
 * 把单个 SSE 事件解析为统一的 StreamEvent。
 */
interface StreamParser {
    fun parse(event: JsonObject): StreamEvent?
}

/**
 * OpenAI Chat Completions 流式格式：
 * { "choices": [{ "delta": { "content": "...", "reasoning_content": "..." } }], "usage": { ... } }
 *
 * 推理类模型（DeepSeek-R1、o 系列、Qwen 等）会把思维链放在：
 * - `reasoning_content`（DeepSeek / Qwen / 多数兼容端点）
 * - `reasoning`（部分网关）
 * - `thinking`（少数实现）
 *
 * 注意：这些字段在普通回答中往往显式返回 `null`，必须用 str() 的 null 安全读取，
 * 否则会把 "null" 字面量拼进思考文本。
 */
class OpenAiParser : StreamParser {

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

        // 先取正文；正文为空时再尝试思考字段（正文优先，避免两者同时出现时错位）
        val content = delta.str("content")
        if (!content.isNullOrEmpty()) {
            return StreamEvent.Delta(content, DeltaKind.CONTENT)
        }

        val reasoning = delta.str("reasoning_content")
            ?: delta.str("reasoning")
            ?: delta.str("thinking")
        if (!reasoning.isNullOrEmpty()) {
            return StreamEvent.Delta(reasoning, DeltaKind.REASONING)
        }
        return null
    }
}

/**
 * Anthropic Messages 流式格式：
 * - message_start: 包含 input_tokens
 * - content_block_start: 声明块类型（text / thinking）
 * - content_block_delta:
 *     · text_delta      → { "type": "text_delta", "text": "..." }
 *     · thinking_delta  → { "type": "thinking_delta", "thinking": "..." }
 * - message_delta: usage.output_tokens
 */
class AnthropicParser : StreamParser {
    private var inputTokens = 0

    override fun parse(event: JsonObject): StreamEvent? {
        val type = event.str("type") ?: return null
        return when (type) {
            "message_start" -> {
                inputTokens = event.obj("message")?.obj("usage")?.int("input_tokens") ?: 0
                null
            }
            "content_block_delta" -> {
                val delta = event.obj("delta") ?: return null
                when (delta.str("type")) {
                    "thinking_delta" -> {
                        val thinking = delta.str("thinking")
                        if (thinking.isNullOrEmpty()) {
                            null
                        } else {
                            StreamEvent.Delta(thinking, DeltaKind.REASONING)
                        }
                    }
                    // text_delta 及其它未标明类型的兼容实现
                    else -> {
                        val text = delta.str("text")
                        if (text.isNullOrEmpty()) {
                            null
                        } else {
                            StreamEvent.Delta(text, DeltaKind.CONTENT)
                        }
                    }
                }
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
