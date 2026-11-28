package net.laohuangmc.aiapi.data

import android.os.SystemClock
import net.laohuangmc.aiapi.data.db.AppDatabase
import net.laohuangmc.aiapi.data.db.LogEntity
import net.laohuangmc.aiapi.data.db.MessageEntity
import net.laohuangmc.aiapi.data.db.ProviderEntity
import net.laohuangmc.aiapi.data.db.SessionEntity
import net.laohuangmc.aiapi.data.model.ChatMode
import net.laohuangmc.aiapi.data.model.ProviderType
import net.laohuangmc.aiapi.network.AiClient
import net.laohuangmc.aiapi.network.AiMessage
import net.laohuangmc.aiapi.network.AiRequest
import net.laohuangmc.aiapi.network.DeltaKind
import net.laohuangmc.aiapi.network.ProviderKind
import net.laohuangmc.aiapi.network.StreamEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * 业务协调层：负责组织请求上下文、调用网络、落库消息与日志。
 */
class ChatRepository(
    private val db: AppDatabase,
    private val client: AiClient
) {

    fun observeSessions(): Flow<List<SessionEntity>> = db.observeSessions()
    fun observeMessages(sessionId: Long): Flow<List<MessageEntity>> = db.observeMessages(sessionId)
    fun observeLogs(): Flow<List<LogEntity>> = db.observeLogs()
    fun observeLogs(sessionId: Long): Flow<List<LogEntity>> = db.observeLogs(sessionId)
    fun observeProviders(): Flow<List<ProviderEntity>> = db.observeProviders()

    suspend fun getProviders() = db.getProviders()
    suspend fun getProvider(id: Long) = db.getProvider(id)
    suspend fun saveProvider(provider: ProviderEntity) = db.upsertProvider(provider)
    suspend fun deleteProvider(id: Long) = db.deleteProvider(id)

    suspend fun createSession(
        provider: ProviderEntity,
        mode: ChatMode,
        systemPrompt: String,
        title: String,
        workModeLevel: String
    ): Long {
        val now = System.currentTimeMillis()
        return db.insertSession(
            SessionEntity(
                title = title,
                providerId = provider.id,
                model = provider.model,
                mode = mode.name,
                systemPrompt = systemPrompt,
                workModeLevel = workModeLevel,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun getSession(id: Long) = db.getSession(id)
    suspend fun updateSession(session: SessionEntity) = db.updateSession(session)
    suspend fun renameSession(id: Long, title: String) = db.renameSession(id, title)
    suspend fun setPinned(id: Long, pinned: Boolean) = db.setSessionPinned(id, pinned)
    suspend fun deleteSession(id: Long) = db.deleteSession(id)
    suspend fun deleteAllSessions() = db.deleteAllSessions()
    suspend fun getMessages(sessionId: Long) = db.getMessages(sessionId)
    suspend fun deleteMessage(id: Long) = db.deleteMessage(id)
    suspend fun clearLogs() = db.clearLogs()
    suspend fun getLogs(sessionId: Long? = null) = db.getLogs(sessionId)
    suspend fun getTemplates() = db.getTemplates()
    suspend fun seedTemplates() = db.seedTemplatesIfEmpty()

    /**
     * 发送一条用户消息并流式接收回复。
     * 该 Flow 会先发出用户消息与占位的助手消息，然后持续发出增量文本片段。
     */
    fun sendMessage(sessionId: Long, userText: String): Flow<SendEvent> = flow {
        val session = db.getSession(sessionId) ?: run {
            emit(SendEvent.Failed("Session not found"))
            return@flow
        }
        val provider = db.getProvider(session.providerId) ?: run {
            emit(SendEvent.Failed("AI configuration for this session is missing"))
            return@flow
        }
        if (provider.apiKey.isBlank()) {
            emit(SendEvent.Failed("Missing API key, please complete it in Config"))
            return@flow
        }

        val now = System.currentTimeMillis()
        db.insertMessage(
            MessageEntity(
                sessionId = sessionId,
                role = "user",
                content = userText,
                createdAt = now
            )
        )
        db.touchSession(sessionId, now)

        val assistantMessageId = db.insertMessage(
            MessageEntity(
                sessionId = sessionId,
                role = "assistant",
                content = "",
                createdAt = now + 1
            )
        )

        // 组装上下文（限制最近 30 条，避免超长请求）
        val history = db.getMessages(sessionId)
            .filter { it.id != assistantMessageId && it.content.isNotBlank() }
            .takeLast(30)
            .map { AiMessage(it.role, it.content) }

        val effectiveSystemPrompt = buildSystemPrompt(session)
        val request = AiRequest(
            providerType = provider.type.toProviderKind(),
            baseUrl = provider.baseUrl,
            apiKey = provider.apiKey,
            model = session.model.ifBlank { provider.model },
            systemPrompt = effectiveSystemPrompt,
            messages = history,
            temperature = provider.temperature,
            maxTokens = provider.maxTokens
        )

        val contentBuilder = StringBuilder()
        val reasoningBuilder = StringBuilder()
        var promptTokens = 0
        var completionTokens = 0
        val startedAt = System.currentTimeMillis()
        var failure: String? = null

        // 流式节流：每个 token 都 emit 会导致 UI 每帧重组 Markdown，
        // 在低端设备（MT6765）上是主要卡顿源。限制到约 60ms 一次，视觉上仍连续。
        var lastEmitAt = 0L

        try {
            client.stream(request).collect { event ->
                when (event) {
                    is StreamEvent.Delta -> {
                        if (event.kind == DeltaKind.REASONING) {
                            reasoningBuilder.append(event.text)
                        } else {
                            contentBuilder.append(event.text)
                        }
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastEmitAt >= STREAM_EMIT_INTERVAL_MS) {
                            lastEmitAt = now
                            emit(
                                SendEvent.Streaming(
                                    messageId = assistantMessageId,
                                    reasoning = reasoningBuilder.toString(),
                                    content = contentBuilder.toString()
                                )
                            )
                        }
                    }
                    is StreamEvent.Usage -> {
                        if (event.promptTokens > 0) promptTokens = event.promptTokens
                        if (event.completionTokens > 0) completionTokens = event.completionTokens
                    }
                    StreamEvent.Completed -> Unit
                }
            }
        } catch (ce: CancellationException) {
            failure = "Cancelled"
            throw ce
        } catch (t: Throwable) {
            failure = t.message ?: "Unknown error"
        } finally {
            val latency = System.currentTimeMillis() - startedAt
            val finalText = contentBuilder.toString()
            val finalReasoning = reasoningBuilder.toString()
            val isError = failure != null

            // 思考已作为独立字段落库，正文单独存储；仅当思考非空时才保留。
            db.updateMessage(
                MessageEntity(
                    id = assistantMessageId,
                    sessionId = sessionId,
                    role = "assistant",
                    content = finalText.ifBlank {
                        if (isError) "⚠️ Request failed: $failure" else ""
                    },
                    reasoning = finalReasoning,
                    createdAt = now + 1,
                    promptTokens = promptTokens,
                    completionTokens = completionTokens,
                    latencyMs = latency,
                    error = isError
                )
            )

            db.insertLog(
                LogEntity(
                    sessionId = sessionId,
                    providerName = provider.name,
                    providerType = provider.type,
                    model = request.model,
                    mode = session.mode,
                    requestPreview = userText.take(400),
                    responsePreview = finalText.take(400),
                    promptTokens = promptTokens,
                    completionTokens = completionTokens,
                    latencyMs = latency,
                    status = if (isError) "ERROR" else "SUCCESS",
                    errorMessage = failure ?: ""
                )
            )
            db.touchSession(sessionId)

            // 首次对话自动生成标题
            if (session.title == "新会话" || session.title.isBlank()) {
                db.renameSession(sessionId, userText.take(24).replace("\n", " "))
            }

            // 补一次最终快照，确保节流期间丢弃的尾部文本不会丢失。
            if (!isError && (finalText.isNotEmpty() || finalReasoning.isNotEmpty())) {
                emit(
                    SendEvent.Streaming(
                        messageId = assistantMessageId,
                        reasoning = finalReasoning,
                        content = finalText
                    )
                )
            }

            if (isError) {
                emit(SendEvent.Failed(failure ?: "Unknown error", assistantMessageId))
            } else {
                emit(
                    SendEvent.Done(
                        messageId = assistantMessageId,
                        promptTokens = promptTokens,
                        completionTokens = completionTokens,
                        latencyMs = latency
                    )
                )
            }
        }
    }

    /**
     * 根据模式与工作级别合成最终系统提示词。
     */
    private fun buildSystemPrompt(session: SessionEntity): String {
        val base = session.systemPrompt.trim()
        val extra = when (session.mode) {
            ChatMode.WORK.name -> buildString {
                appendLine("【工作模式】")
                appendLine("你正在以工作模式协作。请以结果为导向，输出可执行、可验证的产出。")
                when (session.workModeLevel) {
                    "READ_ONLY" -> appendLine("权限级别：只读。仅分析与说明，不提出任何写操作或执行动作。")
                    "AUTONOMOUS" -> appendLine("权限级别：自动。可直接给出完整的执行步骤与结构化任务清单。")
                    else -> appendLine("权限级别：辅助。给出完整方案，但任何改动需用户确认后执行。")
                }
                appendLine("建议结构：结论 → 关键依据 → 操作步骤 → 风险与验证方式。")
            }
            else -> ""
        }
        return listOf(base, extra).filter { it.isNotBlank() }.joinToString("\n\n")
    }

    private fun String.toProviderKind(): ProviderKind = when (this) {
        ProviderType.ANTHROPIC.name -> ProviderKind.ANTHROPIC
        ProviderType.OPENAI_COMPATIBLE.name -> ProviderKind.OPENAI_COMPATIBLE
        else -> ProviderKind.OPENAI
    }

    companion object {
        /**
         * 流式输出的最小发射间隔（毫秒）。
         * 每个 token 都发射会让 UI 每帧重组 Markdown，低端设备上极易掉帧。
         * 60ms ≈ 16fps 的文本刷新，视觉上仍然连贯。
         */
        private const val STREAM_EMIT_INTERVAL_MS = 60L
    }
}

/**
 * 发送过程中的 UI 事件。
 */
sealed interface SendEvent {
    /**
     * 流式片段。reasoning / content 均为累积后的完整文本。
     */
    data class Streaming(
        val messageId: Long,
        val reasoning: String,
        val content: String,
        val reasoningDelta: String = "",
        val contentDelta: String = ""
    ) : SendEvent

    data class Done(
        val messageId: Long,
        val promptTokens: Int,
        val completionTokens: Int,
        val latencyMs: Long
    ) : SendEvent

    data class Failed(val message: String, val messageId: Long = 0) : SendEvent
}
