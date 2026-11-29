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
import net.laohuangmc.aiapi.workspace.PermissionLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * 业务协调层：负责组织请求上下文、调用网络、落库消息与日志。
 */
class ChatRepository(
    private val db: AppDatabase,
    private val client: AiClient,
    /** 工作模式工具调用所需的依赖，延迟注入避免启动开销 */
    private val toolRegistry: net.laohuangmc.aiapi.agent.ToolRegistry? = null,
    private val toolExecutor: net.laohuangmc.aiapi.agent.ToolExecutor? = null,
    private val workspaceManager: net.laohuangmc.aiapi.workspace.WorkspaceManager? = null,
    private val capabilityManager: net.laohuangmc.aiapi.capability.CapabilityManager? = null,
    private val searchService: net.laohuangmc.aiapi.search.SearchService? = null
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
        permissionLevel: String = PermissionLevel.STRICT.name,
        workspaceUri: String? = null,
        searchEnabled: Boolean = false
    ): Long {
        val now = System.currentTimeMillis()
        return db.insertSession(
            SessionEntity(
                title = title,
                providerId = provider.id,
                model = provider.model,
                mode = mode.name,
                systemPrompt = systemPrompt,
                permissionLevel = permissionLevel,
                workspaceUri = workspaceUri,
                searchEnabled = searchEnabled,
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

    // ---------------------------------------------------------- 联网搜索配置
    fun observeSearchConfigs() = db.observeSearchConfigs()
    suspend fun getSearchConfigs() = db.getSearchConfigs()
    suspend fun saveSearchConfig(config: net.laohuangmc.aiapi.data.db.SearchConfigEntity) =
        db.upsertSearchConfig(config)
    suspend fun deleteSearchConfig(id: Long) = db.deleteSearchConfig(id)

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
        val recentHistory = db.getMessages(sessionId)
            .filter { it.id != assistantMessageId && it.content.isNotBlank() }
            .takeLast(30)
            .map { AiMessage(it.role, it.content) }
        val history = recentHistory

        val effectiveSystemPrompt = buildSystemPrompt(session)

        // 工作模式且能力齐备时，走 Agent 循环（支持工具调用）
        val useAgent = session.mode == ChatMode.WORK.name &&
            toolRegistry != null && toolExecutor != null &&
            workspaceManager != null && capabilityManager != null

        if (useAgent) {
            runAgentTurn(
                sessionId = sessionId,
                assistantMessageId = assistantMessageId,
                session = session,
                provider = provider,
                userText = userText,
                history = recentHistory,
                systemPrompt = effectiveSystemPrompt
            )
            return@flow
        }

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
                    // 普通聊天链路不使用工具，忽略工具事件
                    is StreamEvent.ToolCallReady -> Unit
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
     * 工作模式的 Agent 执行路径：支持多轮工具调用。
     */
    private suspend fun kotlinx.coroutines.flow.FlowCollector<SendEvent>.runAgentTurn(
        sessionId: Long,
        assistantMessageId: Long,
        session: SessionEntity,
        provider: ProviderEntity,
        userText: String,
        history: List<AiMessage>,
        systemPrompt: String
    ) {
        val registry = toolRegistry ?: return
        val executor = toolExecutor ?: return
        val wsManager = workspaceManager ?: return
        val capManager = capabilityManager ?: return

        val level = net.laohuangmc.aiapi.workspace.PermissionLevel.fromName(session.permissionLevel)
        val searchConfig = if (session.searchEnabled) {
            runCatching { db.getEnabledSearchConfig() }.getOrNull()
        } else {
            null
        }

        val toolContext = net.laohuangmc.aiapi.agent.ToolContext(
            workspaceUri = session.workspaceUri,
            permissionLevel = level,
            workspaceManager = wsManager,
            capabilityManager = capManager,
            searchService = if (session.searchEnabled) searchService else null,
            searchConfig = searchConfig
        )

        val protocol = if (provider.type == ProviderType.ANTHROPIC.name) {
            net.laohuangmc.aiapi.agent.AnthropicToolProtocol
        } else {
            net.laohuangmc.aiapi.agent.OpenAiToolProtocol
        }

        val loop = net.laohuangmc.aiapi.agent.AgentLoop(client, registry, executor, protocol)
        val config = net.laohuangmc.aiapi.agent.AgentRunConfig(
            providerKind = provider.type.toProviderKind(),
            baseUrl = provider.baseUrl,
            apiKey = provider.apiKey,
            model = session.model.ifBlank { provider.model },
            systemPrompt = systemPrompt,
            temperature = provider.temperature,
            maxTokens = provider.maxTokens,
            permissionLevel = level,
            searchEnabled = session.searchEnabled,
            workspaceUri = session.workspaceUri,
            searchConfig = searchConfig
        )

        val startedAt = System.currentTimeMillis()
        val contentBuilder = StringBuilder()
        val reasoningBuilder = StringBuilder()
        val toolRecords = mutableListOf<net.laohuangmc.aiapi.agent.ToolCallRecord>()
        var promptTokens = 0
        var completionTokens = 0
        var failure: String? = null
        var lastEmitAt = 0L

        try {
            loop.run(
                history = history,
                userInput = userText,
                context = toolContext,
                config = config
            ) { event ->
                when (event) {
                    is net.laohuangmc.aiapi.agent.AgentEvent.ContentDelta -> {
                        contentBuilder.append(event.text)
                        val nowMs = SystemClock.elapsedRealtime()
                        if (nowMs - lastEmitAt >= STREAM_EMIT_INTERVAL_MS) {
                            lastEmitAt = nowMs
                            emit(
                                SendEvent.Streaming(
                                    messageId = assistantMessageId,
                                    reasoning = reasoningBuilder.toString(),
                                    content = contentBuilder.toString()
                                )
                            )
                        }
                    }

                    is net.laohuangmc.aiapi.agent.AgentEvent.ReasoningDelta -> {
                        reasoningBuilder.append(event.text)
                    }

                    is net.laohuangmc.aiapi.agent.AgentEvent.Usage -> {
                        promptTokens += event.promptTokens
                        completionTokens += event.completionTokens
                    }

                    is net.laohuangmc.aiapi.agent.AgentEvent.ToolFinished -> {
                        emit(
                            SendEvent.ToolExecuted(
                                messageId = assistantMessageId,
                                toolName = event.result.toolName,
                                summary = event.result.summary,
                                success = event.result.success
                            )
                        )
                    }

                    is net.laohuangmc.aiapi.agent.AgentEvent.Done -> {
                        toolRecords.clear()
                        toolRecords += event.toolRecords
                    }

                    is net.laohuangmc.aiapi.agent.AgentEvent.Failed -> {
                        failure = event.message
                    }

                    is net.laohuangmc.aiapi.agent.AgentEvent.ToolCallsStarted -> Unit
                }
            }
        } catch (ce: CancellationException) {
            failure = "Cancelled"
        } catch (t: Throwable) {
            failure = t.message ?: "Unknown error"
        }

        val latency = System.currentTimeMillis() - startedAt
        val finalText = contentBuilder.toString()
        val finalReasoning = reasoningBuilder.toString()
        val isError = failure != null

        // 工具调用记录序列化
        val toolCallsJson = runCatching {
            net.laohuangmc.aiapi.network.json.encodeToString(
                kotlinx.serialization.builtins.ListSerializer(
                    net.laohuangmc.aiapi.agent.ToolCallRecord.serializer()
                ),
                toolRecords
            )
        }.getOrDefault("[]")

        db.updateMessage(
            MessageEntity(
                id = assistantMessageId,
                sessionId = sessionId,
                role = "assistant",
                content = finalText.ifBlank {
                    if (isError) "⚠️ Request failed: $failure" else ""
                },
                reasoning = finalReasoning,
                toolCalls = toolCallsJson,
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
                model = config.model,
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

        if (session.title == "新会话" || session.title.isBlank()) {
            db.renameSession(sessionId, userText.take(24).replace("\n", " "))
        }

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

    /**
     * 根据模式、权限档位、工作目录与搜索开关合成最终系统提示词。
     *
     * 重构说明：旧版仅拼接一句「你正在以工作模式协作」，属于名义上的模式。
     * 新版会告知模型：具体能调用的工具、当前权限的硬约束、工作目录边界、
     * 以及完成任务时的行为准则。
     */
    private fun buildSystemPrompt(session: SessionEntity): String {
        val base = session.systemPrompt.trim()
        val extra = when (session.mode) {
            ChatMode.WORK.name -> buildWorkModePrompt(session)
            else -> buildChatModePrompt(session)
        }
        return listOf(base, extra).filter { it.isNotBlank() }.joinToString("\n\n")
    }

    /** 工作模式：声明工具能力与硬约束。 */
    private fun buildWorkModePrompt(session: SessionEntity): String {
        val level = PermissionLevel.fromName(session.permissionLevel)
        return buildString {
            appendLine("【工作模式】")
            appendLine("你正在以任务执行者的身份协作。你的目标不是建议，而是把任务做完。")
            appendLine()

            appendLine("## 可用工具")
            appendLine("- list_files(path)：列出目录内容")
            appendLine("- read_file(path)：读取文件内容")
            if (level.canWrite) {
                appendLine("- write_file(path, content)：写入或覆盖文件")
                appendLine("- create_dir(path)：创建目录")
                appendLine("- delete_file(path)：删除文件")
            }
            if (level.canRunCommand) {
                appendLine("- run_command(command)：执行 shell 命令")
            }
            if (session.searchEnabled) {
                appendLine("- web_search(query)：联网搜索")
                appendLine("- fetch_url(url)：抓取网页正文")
            }
            appendLine()

            appendLine("## 当前权限：${level.name}")
            when (level) {
                PermissionLevel.STRICT -> {
                    appendLine("你只能读取工作目录内的文件。禁止写入、修改、删除任何文件；禁止执行命令。")
                    appendLine("如果任务需要写操作，请明确告知用户需要提升权限，不要尝试绕过。")
                }
                PermissionLevel.WORKSPACE_WRITE -> {
                    appendLine("你可以在工作目录内自由读写文件。")
                    appendLine("执行 shell 命令会弹出用户确认，因此仅在必要时调用，并说明命令用途。")
                    appendLine("不得尝试访问工作目录之外的路径。")
                }
                PermissionLevel.FULL -> {
                    appendLine("你拥有完整权限：可读写任意可达路径，命令会直接执行。")
                    appendLine("正因为权限高，你必须格外谨慎：")
                    appendLine("  • 删改前先读取确认目标内容")
                    appendLine("  • 优先使用相对路径与工作目录")
                    appendLine("  • 不确定的命令先解释再执行")
                    appendLine("  • 绝不执行可能损坏系统的操作（如格式化、清空根目录）")
                }
            }
            session.workspaceUri?.let {
                appendLine()
                appendLine("## 工作目录")
                appendLine("已设置工作区，所有相对路径以此为准。路径参数请优先使用相对路径。")
            }
            appendLine()

            appendLine("## 行为准则")
            appendLine("1. 先观察再行动：不确定文件内容时先用 read_file 或 list_files 确认。")
            appendLine("2. 一步一验证：每次工具调用后检查结果，失败则调整策略而非重复相同调用。")
            appendLine("3. 结果导向：最终回答必须说明「做了什么、产生了什么、如何验证」，而非仅描述计划。")
            appendLine("4. 拒绝幻觉：不要虚构文件内容或命令输出，一切结论必须基于真实工具返回值。")
            appendLine("5. 风险透明：涉及不可逆操作时，先说明后果再执行。")
        }
    }

    /** 聊天模式：仅在启用搜索时补充说明。 */
    private fun buildChatModePrompt(session: SessionEntity): String {
        if (!session.searchEnabled) return ""
        return buildString {
            appendLine("【联网搜索已启用】")
            appendLine("当问题涉及实时信息、最新版本、当前事件或你不确定的事实时，")
            appendLine("请调用 web_search 获取权威信息，必要时用 fetch_url 读取原文。")
            appendLine("回答时请注明信息来源。")
        }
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

    /**
     * 一个工具执行完成。
     */
    data class ToolExecuted(
        val messageId: Long,
        val toolName: String,
        val summary: String,
        val success: Boolean
    ) : SendEvent

    data class Done(
        val messageId: Long,
        val promptTokens: Int,
        val completionTokens: Int,
        val latencyMs: Long
    ) : SendEvent

    data class Failed(val message: String, val messageId: Long = 0) : SendEvent
}
