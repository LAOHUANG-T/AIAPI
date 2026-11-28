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

fun messagesToJson(messages: List<AiMessage>): JsonArray = buildJsonArray {
    messages.forEach { m ->
        add(
            buildJsonObject {
                put("role", m.role)
                put("content", m.content)
            }
        )
    }
}
