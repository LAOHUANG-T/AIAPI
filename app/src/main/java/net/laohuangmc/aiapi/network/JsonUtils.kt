package net.laohuangmc.aiapi.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    encodeDefaults = true
    explicitNulls = false
}

/**
 * 安全读取字符串字段。
 *
 * 注意：不能用 `jsonPrimitive.content` —— 当 JSON 值为 null 时它会返回 "null" 字面量，
 * 从而污染思考文本。这里改用 contentOrNull，非字符串类型（数字/布尔）回退到 content。
 */
fun JsonElement?.str(key: String): String? {
    val obj = this as? JsonObject ?: return null
    val element = obj[key] ?: return null
    val primitive: JsonPrimitive = element as? JsonPrimitive ?: return null
    if (primitive is kotlinx.serialization.json.JsonNull) return null
    return primitive.contentOrNull ?: primitive.content.takeIf { it != "null" }
}

fun JsonElement?.int(key: String): Int? {
    val obj = this as? JsonObject ?: return null
    val element = obj[key] ?: return null
    val primitive: JsonPrimitive = element as? JsonPrimitive ?: return null
    if (primitive is kotlinx.serialization.json.JsonNull) return null
    return primitive.intOrNull
}

fun JsonElement?.obj(key: String): JsonElement? {
    val o = this as? JsonObject ?: return null
    return o[key]
}

fun JsonElement?.arr(key: String): JsonArray? {
    val o = this as? JsonObject ?: return null
    val element = o[key] ?: return null
    return runCatching { element.jsonArray }.getOrNull()
}

fun JsonArray?.firstElement(): JsonElement? {
    val a = this ?: return null
    if (a.isEmpty()) return null
    return a.first()
}

/**
 * OpenAI 格式的消息序列化。
 *
 * 工具相关结构：
 * - assistant 带工具调用：{"role":"assistant","content":null,"tool_calls":[...]}
 * - tool 结果：{"role":"tool","tool_call_id":"...","content":"..."}
 */
fun messagesToJson(messages: List<AiMessage>): JsonArray = buildJsonArray {
    messages.forEach { m ->
        add(
            buildJsonObject {
                put("role", m.role)
                when {
                    m.role == "tool" -> {
                        m.toolCallId?.let { put("tool_call_id", it) }
                        put("content", m.content)
                    }
                    m.toolCallsJson != null -> {
                        // 带工具调用的 assistant 消息
                        put("content", m.content.ifBlank { "" })
                        runCatching { json.parseToJsonElement(m.toolCallsJson) }
                            .getOrNull()
                            ?.let { put("tool_calls", it) }
                    }
                    else -> put("content", m.content)
                }
            }
        )
    }
}

/**
 * Anthropic 格式的消息序列化。
 *
 * Anthropic 的差异：
 * - 内容为 block 数组：[{"type":"text","text":"..."}, {"type":"tool_use",...}]
 * - 工具结果作为 user 消息里的 tool_result block
 */
fun anthropicMessagesToJson(messages: List<AiMessage>): JsonArray = buildJsonArray {
    messages.forEach { m ->
        val contentBlocks: JsonArray = when {
            m.role == "tool" -> buildJsonArray {
                add(
                    buildJsonObject {
                        put("type", "tool_result")
                        m.toolCallId?.let { put("tool_use_id", it) }
                        put("content", m.content)
                    }
                )
            }
            m.toolCallsJson != null -> {
                buildJsonArray {
                    if (m.content.isNotBlank()) {
                        add(
                            buildJsonObject {
                                put("type", "text")
                                put("text", m.content)
                            }
                        )
                    }
                    // 把 OpenAI 风格的 tool_calls 转成 Anthropic 的 tool_use block
                    runCatching { json.parseToJsonElement(m.toolCallsJson) }.getOrNull()
                        ?.let { element ->
                            (element as? JsonArray)?.forEach { tc ->
                                val id = tc.str("id").orEmpty()
                                val fn = tc.obj("function")
                                val name = fn.str("name").orEmpty()
                                val argsRaw = fn.str("arguments").orEmpty()
                                add(
                                    buildJsonObject {
                                        put("type", "tool_use")
                                        put("id", id)
                                        put("name", name)
                                        runCatching {
                                            json.parseToJsonElement(argsRaw)
                                        }.getOrNull()?.let { put("input", it) }
                                    }
                                )
                            }
                        }
                }
            }
            else -> buildJsonArray {
                add(
                    buildJsonObject {
                        put("type", "text")
                        put("text", m.content)
                    }
                )
            }
        }

        // tool 结果在 Anthropic 中挂在 user 角色下
        val role = if (m.role == "tool") "user" else m.role
        add(
            buildJsonObject {
                put("role", role)
                put("content", contentBlocks)
            }
        )
    }
}
