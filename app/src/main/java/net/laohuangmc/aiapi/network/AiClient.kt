package net.laohuangmc.aiapi.network

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import java.util.concurrent.TimeUnit

/**
 * 统一的 AI 调用客户端，负责将 OpenAI / Anthropic 的差异封装起来。
 */
class AiClient(
    private val httpClient: OkHttpClient = defaultClient()
) {

    /**
     * 发起流式补全。返回的 Flow 会依次发出增量文本、用量统计与完成事件。
     * 调用方取消协程即可中断请求。
     */
    fun stream(request: AiRequest): Flow<StreamEvent> = callbackFlow {
        val spec = buildRequestSpec(request)
        val httpRequest = Request.Builder()
            .url(spec.url)
            .post(spec.body.toRequestBody(JSON_MEDIA))
            .apply { spec.headers.forEach { (k, v) -> addHeader(k, v) } }
            .build()

        val factory = EventSources.createFactory(httpClient)
        val listener = object : EventSourceListener() {
            override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                if (data.isBlank() || data == "[DONE]") return
                val parsed = runCatching { json.parseToJsonElement(data) as JsonObject }.getOrNull()
                    ?: return
                spec.parser.parse(parsed)?.let { trySend(it) }
            }

            override fun onClosed(eventSource: EventSource) {
                // 先把解析器内部聚合的完整工具调用吐出
                spec.parser.finish().forEach { trySend(it) }
                trySend(StreamEvent.Completed)
                close()
            }

            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                val message = buildString {
                    append(t?.message ?: "网络请求失败")
                    val body = runCatching { response?.body?.string() }.getOrNull()
                    if (!body.isNullOrBlank()) {
                        append(" | HTTP ")
                        append(response?.code ?: 0)
                        append(": ")
                        append(body.take(600))
                    }
                }
                close(AiApiException(message, response?.code ?: -1))
            }
        }

        val source = factory.newEventSource(httpRequest, listener)
        awaitClose { source.cancel() }
    }

    // ------------------------------------------------------------- 请求构建

    private fun buildRequestSpec(req: AiRequest): RequestSpec = when (req.providerType) {
        ProviderKind.ANTHROPIC -> anthropicSpec(req)
        ProviderKind.OPENAI, ProviderKind.OPENAI_COMPATIBLE -> openAiSpec(req)
    }

    private fun openAiSpec(req: AiRequest): RequestSpec {
        val messages = buildList {
            if (req.systemPrompt.isNotBlank()) {
                add(AiMessage("system", req.systemPrompt))
            }
            addAll(req.messages)
        }
        val body = buildJsonObject {
            put("model", req.model)
            put("stream", req.stream)
            put("temperature", req.temperature)
            put("max_tokens", req.maxTokens)
            put("messages", messagesToJson(messages))
            if (req.stream) {
                put("stream_options", buildJsonObject { put("include_usage", true) })
            }
            req.toolsJson?.let { tools ->
                runCatching {
                    json.parseToJsonElement(tools)
                }.getOrNull()?.let { put("tools", it) }
            }
        }
        return RequestSpec(
            url = "${req.baseUrl.trimEnd('/')}/chat/completions",
            headers = mapOf(
                "Authorization" to "Bearer ${req.apiKey}",
                "Content-Type" to "application/json"
            ),
            body = body.toString(),
            parser = OpenAiParser()
        )
    }

    private fun anthropicSpec(req: AiRequest): RequestSpec {
        val body = buildJsonObject {
            put("model", req.model)
            put("stream", req.stream)
            put("max_tokens", req.maxTokens)
            put("temperature", req.temperature)
            if (req.systemPrompt.isNotBlank()) {
                put("system", req.systemPrompt)
            }
            put("messages", anthropicMessagesToJson(req.messages.filter { it.role != "system" }))
            req.toolsJson?.let { tools ->
                runCatching {
                    json.parseToJsonElement(tools)
                }.getOrNull()?.let { put("tools", it) }
            }
        }
        return RequestSpec(
            url = "${req.baseUrl.trimEnd('/')}/messages",
            headers = mapOf(
                "x-api-key" to req.apiKey,
                "anthropic-version" to "2023-06-01",
                "Content-Type" to "application/json"
            ),
            body = body.toString(),
            parser = AnthropicParser()
        )
    }

    private data class RequestSpec(
        val url: String,
        val headers: Map<String, String>,
        val body: String,
        val parser: StreamParser
    )

    companion object {
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.SECONDS) // 流式响应需要无读超时
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
