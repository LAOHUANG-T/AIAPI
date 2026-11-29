package net.laohuangmc.aiapi.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import net.laohuangmc.aiapi.data.ChatRepository
import net.laohuangmc.aiapi.data.ReportGenerator
import net.laohuangmc.aiapi.data.SendEvent
import net.laohuangmc.aiapi.data.db.LogEntity
import net.laohuangmc.aiapi.data.db.MessageEntity
import net.laohuangmc.aiapi.data.db.ProviderEntity
import net.laohuangmc.aiapi.data.db.SessionEntity
import net.laohuangmc.aiapi.R
import net.laohuangmc.aiapi.data.model.ChatMode
import net.laohuangmc.aiapi.i18n.LanguageManager

/**
 * 全局业务状态。
 *
 * 启动优化：所有数据库查询都用 `SharingStarted.WhileSubscribed`，
 * 只有真正有 UI 订阅时才会执行 SQL。日志与模板等非首屏数据完全惰性化，
 * 避免首帧期间与渲染争抢 IO。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    application: Application,
    private val repo: ChatRepository
) : AndroidViewModel(application) {

    /** 用当前语言包装过的 Context，用于把资源 id 解析为用户可见文案。 */
    private fun localizedString(id: Int): String =
        LanguageManager.wrap(getApplication()).getString(id)

    private fun localizedString(id: Int, vararg args: Any): String =
        LanguageManager.wrap(getApplication()).getString(id, *args)

    val sessions: StateFlow<List<SessionEntity>> =
        repo.observeSessions()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val providers: StateFlow<List<ProviderEntity>> =
        repo.observeProviders()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** 联网搜索配置 */
    val searchConfigs: StateFlow<List<net.laohuangmc.aiapi.data.db.SearchConfigEntity>> =
        repo.observeSearchConfigs()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun saveSearchConfig(config: net.laohuangmc.aiapi.data.db.SearchConfigEntity) {
        viewModelScope.launch {
            repo.saveSearchConfig(config)
            _notice.value = localizedString(R.string.search_saved)
        }
    }

    fun deleteSearchConfig(id: Long) {
        viewModelScope.launch { repo.deleteSearchConfig(id) }
    }

    /**
     * 日志列表。只在「日志」页真正显示时才发起查询，
     * 避免应用启动时为一张可能用不到的表格做全表扫描。
     */
    val logs: StateFlow<List<LogEntity>> =
        repo.observeLogs()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _currentSessionId = MutableStateFlow<Long?>(null)
    val currentSessionId: StateFlow<Long?> = _currentSessionId.asStateFlow()

    /** 流式输出中的思考过程（累积文本，未落库）。 */
    private val _streamingReasoning = MutableStateFlow("")
    val streamingReasoning: StateFlow<String> = _streamingReasoning.asStateFlow()

    /** 流式输出中的正文（累积文本，未落库）。 */
    private val _streamingText = MutableStateFlow("")
    val streamingText: StateFlow<String> = _streamingText.asStateFlow()

    /** 当前正在执行的工具（用于 UI 实时提示），无工具时为空 */
    private val _activeToolStatus = MutableStateFlow<String?>(null)
    val activeToolStatus: StateFlow<String?> = _activeToolStatus.asStateFlow()

    private val _isStreaming = MutableStateFlow(false)
    val isStreaming: StateFlow<Boolean> = _isStreaming.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    /** 当前会话消息。 */
    val currentMessages: StateFlow<List<MessageEntity>> =
        _currentSessionId
            .flatMapLatest { id ->
                if (id == null) flowOf(emptyList()) else repo.observeMessages(id)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val currentSession: StateFlow<SessionEntity?> =
        combine(_currentSessionId, sessions) { id, list ->
            id?.let { sid -> list.firstOrNull { it.id == sid } }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var sendJob: Job? = null

    /**
     * 启动优化：不再在 ViewModel 初始化时立即读写数据库。
     * seedTemplates 会在首帧期间与 UI 渲染争抢主线程/IO，
     * 改为延迟到真正需要模板的时机（打开新建会话对话框）。
     */
    private var templatesSeeded = false

    fun ensureTemplatesSeeded() {
        if (templatesSeeded) return
        templatesSeeded = true
        viewModelScope.launch { repo.seedTemplates() }
    }

    // ------------------------------------------------------------------ 会话

    fun selectSession(id: Long?) {
        _currentSessionId.value = id
        _streamingReasoning.value = ""
        _streamingText.value = ""
        _errorMessage.value = null
    }

    fun createSession(
        provider: ProviderEntity,
        mode: ChatMode,
        systemPrompt: String,
        permissionLevel: String = "STRICT",
        workspaceUri: String? = null,
        searchEnabled: Boolean = false
    ) {
        viewModelScope.launch {
            val id = repo.createSession(
                provider = provider,
                mode = mode,
                systemPrompt = systemPrompt,
                title = "新会话",
                permissionLevel = permissionLevel,
                workspaceUri = workspaceUri,
                searchEnabled = searchEnabled
            )
            _currentSessionId.value = id
        }
    }

    fun renameSession(id: Long, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch { repo.renameSession(id, title.trim()) }
    }

    fun deleteSession(id: Long) {
        viewModelScope.launch {
            repo.deleteSession(id)
            if (_currentSessionId.value == id) {
                _currentSessionId.value = sessions.value.firstOrNull { it.id != id }?.id
            }
        }
    }

    fun togglePin(session: SessionEntity) {
        viewModelScope.launch { repo.setPinned(session.id, !session.pinned) }
    }

    fun deleteAllSessions() {
        viewModelScope.launch {
            repo.deleteAllSessions()
            _currentSessionId.value = null
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            repo.clearLogs()
            _notice.value = localizedString(R.string.notice_logs_cleared)
        }
    }

    fun updateSessionSettings(
        session: SessionEntity,
        systemPrompt: String,
        mode: ChatMode,
        permissionLevel: String = session.permissionLevel,
        workspaceUri: String? = session.workspaceUri,
        searchEnabled: Boolean = session.searchEnabled,
        providerId: Long = session.providerId,
        model: String = session.model
    ) {
        viewModelScope.launch {
            repo.updateSession(
                session.copy(
                    systemPrompt = systemPrompt,
                    mode = mode.name,
                    permissionLevel = permissionLevel,
                    workspaceUri = workspaceUri,
                    searchEnabled = searchEnabled,
                    providerId = providerId,
                    model = model,
                    updatedAt = System.currentTimeMillis()
                )
            )
            _notice.value = localizedString(R.string.notice_session_updated)
        }
    }

    // ------------------------------------------------------------------ 发送

    fun send(text: String) {
        val sessionId = _currentSessionId.value ?: return
        if (text.isBlank() || _isStreaming.value) return

        _isStreaming.value = true
        _streamingText.value = ""
        _errorMessage.value = null

        sendJob = viewModelScope.launch {
            try {
                repo.sendMessage(sessionId, text.trim()).collect { event ->
                    when (event) {
                        is SendEvent.Streaming -> {
                            _streamingReasoning.value = event.reasoning
                            _streamingText.value = event.content
                        }
                        is SendEvent.ToolExecuted -> {
                            _activeToolStatus.value = buildString {
                                append(event.toolName)
                                append(": ")
                                append(event.summary)
                            }
                        }
                        is SendEvent.Done -> {
                            _streamingReasoning.value = ""
                            _streamingText.value = ""
                            _activeToolStatus.value = null
                        }
                        is SendEvent.Failed -> {
                            _errorMessage.value = event.message
                            _streamingReasoning.value = ""
                            _streamingText.value = ""
                            _activeToolStatus.value = null
                        }
                    }
                }
            } finally {
                _isStreaming.value = false
                _streamingReasoning.value = ""
                _streamingText.value = ""
            }
        }
    }

    fun stopStreaming() {
        sendJob?.cancel()
        sendJob = null
        _isStreaming.value = false
        _streamingText.value = ""
    }

    /**
     * 重新发送最后一条用户消息（用于请求失败后重试）。
     */
    fun retryLast() {
        if (_isStreaming.value) return
        val sessionId = _currentSessionId.value ?: return
        viewModelScope.launch {
            val history = repo.getMessages(sessionId)
            val lastUser = history.lastOrNull { it.role == "user" && it.content.isNotBlank() }
                ?: return@launch
            // 删除尾部失败的助手消息，避免重复
            history.lastOrNull()?.let { tail ->
                if (tail.role == "assistant" && tail.error) {
                    repo.deleteMessage(tail.id)
                }
            }
            _isStreaming.value = true
            _streamingText.value = ""
            _errorMessage.value = null
            sendJob = launch {
                try {
                    repo.sendMessage(sessionId, lastUser.content).collect { event ->
                        when (event) {
                            is SendEvent.Streaming -> {
                                _streamingReasoning.value = event.reasoning
                                _streamingText.value = event.content
                            }
                            is SendEvent.ToolExecuted -> {
                                _activeToolStatus.value =
                                    "${event.toolName}: ${event.summary}"
                            }
                            is SendEvent.Done -> {
                                _streamingReasoning.value = ""
                                _streamingText.value = ""
                                _activeToolStatus.value = null
                            }
                            is SendEvent.Failed -> {
                                _errorMessage.value = event.message
                                _streamingReasoning.value = ""
                                _streamingText.value = ""
                            }
                        }
                    }
                } finally {
                    _isStreaming.value = false
                    _streamingReasoning.value = ""
                    _streamingText.value = ""
                }
            }
        }
    }

    fun deleteMessage(id: Long) {
        viewModelScope.launch { repo.deleteMessage(id) }
    }

    /**
     * 将会话导出为 Markdown 文本。
     */
    suspend fun exportSessionMarkdown(sessionId: Long): String? {
        val session = repo.getSession(sessionId) ?: return null
        val messages = repo.getMessages(sessionId)
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
        return buildString {
            appendLine("# ${session.title}")
            appendLine()
            appendLine("- 模型：${session.model}")
            appendLine("- 模式：${if (session.mode == "WORK") "工作模式" else "聊天模式"}")
            appendLine("- 创建时间：${fmt.format(java.util.Date(session.createdAt))}")
            appendLine()
            if (session.systemPrompt.isNotBlank()) {
                appendLine("## 系统提示词")
                appendLine()
                appendLine(session.systemPrompt)
                appendLine()
            }
            appendLine("## 对话记录")
            appendLine()
            messages.forEach { m ->
                val who = if (m.role == "user") "用户" else "助手"
                appendLine("### $who")
                appendLine()
                appendLine(m.content)
                if (m.completionTokens > 0) {
                    appendLine()
                    appendLine("_${m.promptTokens}→${m.completionTokens} tokens · ${m.latencyMs}ms_")
                }
                appendLine()
            }
            appendLine("---")
            appendLine("_导出自 AI API 接入软件_")
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun clearNotice() {
        _notice.value = null
    }

    fun showNotice(msg: String) {
        _notice.value = msg
    }

    // ------------------------------------------------------------------ 配置

    fun saveProvider(provider: ProviderEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            if (provider.name.isBlank()) {
                _errorMessage.value = localizedString(R.string.settings_need_name)
                return@launch
            }
            if (provider.apiKey.isBlank()) {
                _errorMessage.value = localizedString(R.string.settings_need_key)
                return@launch
            }
            repo.saveProvider(provider)
            _notice.value = localizedString(R.string.settings_saved)
            onDone()
        }
    }

    fun deleteProvider(id: Long) {
        viewModelScope.launch {
            repo.deleteProvider(id)
            _notice.value = localizedString(R.string.settings_deleted)
        }
    }

    // ------------------------------------------------------------------ 报告

    suspend fun buildReport(): String {
        val allLogs = repo.getLogs(null)
        val allSessions = sessions.value
        return ReportGenerator.buildMarkdown(allLogs, allSessions)
    }

    suspend fun sessionLogs(sessionId: Long): List<LogEntity> = repo.getLogs(sessionId)

    companion object {
        fun factory(application: Application, repo: ChatRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    MainViewModel(application, repo) as T
            }
    }
}
