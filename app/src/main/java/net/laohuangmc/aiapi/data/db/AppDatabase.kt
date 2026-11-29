package net.laohuangmc.aiapi.data.db

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * 轻量级 SQLite 持久层。
 * 使用 SQLiteOpenHelper 手写实现，避免注解处理器与构建插件兼容性问题。
 */
class AppDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    /** 任何表变更后递增，用于驱动 Flow 重新查询。 */
    private val revision = MutableStateFlow(0L)

    private fun notifyChanged() {
        revision.value = revision.value + 1
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE providers (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                type TEXT NOT NULL,
                baseUrl TEXT NOT NULL,
                apiKey TEXT NOT NULL,
                model TEXT NOT NULL,
                models TEXT NOT NULL DEFAULT '',
                temperature REAL NOT NULL DEFAULT 0.7,
                maxTokens INTEGER NOT NULL DEFAULT 2048,
                enabled INTEGER NOT NULL DEFAULT 1,
                createdAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE sessions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                providerId INTEGER NOT NULL,
                model TEXT NOT NULL,
                mode TEXT NOT NULL,
                systemPrompt TEXT NOT NULL,
                permissionLevel TEXT NOT NULL DEFAULT 'STRICT',
                workspaceUri TEXT,
                searchEnabled INTEGER NOT NULL DEFAULT 0,
                pinned INTEGER NOT NULL DEFAULT 0,
                createdAt INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE messages (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                sessionId INTEGER NOT NULL,
                role TEXT NOT NULL,
                content TEXT NOT NULL,
                reasoning TEXT NOT NULL DEFAULT '',
                toolCalls TEXT NOT NULL DEFAULT '[]',
                attachments TEXT NOT NULL DEFAULT '[]',
                createdAt INTEGER NOT NULL,
                promptTokens INTEGER NOT NULL DEFAULT 0,
                completionTokens INTEGER NOT NULL DEFAULT 0,
                latencyMs INTEGER NOT NULL DEFAULT 0,
                error INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_messages_session ON messages(sessionId)")
        db.execSQL(
            """
            CREATE TABLE logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                sessionId INTEGER NOT NULL,
                providerName TEXT NOT NULL,
                providerType TEXT NOT NULL,
                model TEXT NOT NULL,
                mode TEXT NOT NULL,
                requestPreview TEXT NOT NULL,
                responsePreview TEXT NOT NULL,
                promptTokens INTEGER NOT NULL DEFAULT 0,
                completionTokens INTEGER NOT NULL DEFAULT 0,
                latencyMs INTEGER NOT NULL DEFAULT 0,
                status TEXT NOT NULL,
                errorMessage TEXT NOT NULL DEFAULT '',
                createdAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_logs_session ON logs(sessionId)")
        db.execSQL(
            """
            CREATE TABLE prompt_templates (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                content TEXT NOT NULL,
                mode TEXT NOT NULL DEFAULT 'CHAT',
                builtIn INTEGER NOT NULL DEFAULT 0,
                createdAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE search_configs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                provider TEXT NOT NULL,
                endpoint TEXT NOT NULL,
                apiKey TEXT NOT NULL DEFAULT '',
                enabled INTEGER NOT NULL DEFAULT 1,
                createdAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // 增量迁移，保留用户已有的配置、会话与日志。
        if (oldVersion < 2) {
            // v2：消息表新增 reasoning 字段，用于分离存储思考过程。
            db.execSQL("ALTER TABLE messages ADD COLUMN reasoning TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 3) {
            // v3：工作模式重构。
            // - 会话表：旧的三档 workModeLevel 改为 permissionLevel，并新增工作目录与搜索开关
            db.execSQL(
                "ALTER TABLE sessions ADD COLUMN permissionLevel TEXT NOT NULL DEFAULT 'STRICT'"
            )
            db.execSQL("ALTER TABLE sessions ADD COLUMN workspaceUri TEXT")
            db.execSQL("ALTER TABLE sessions ADD COLUMN searchEnabled INTEGER NOT NULL DEFAULT 0")
            // 旧字段的语义映射：READ_ONLY→STRICT，ASSISTED→WORKSPACE_WRITE，AUTONOMOUS→FULL
            runCatching {
                db.execSQL(
                    "UPDATE sessions SET permissionLevel = " +
                        "CASE workModeLevel " +
                        "WHEN 'READ_ONLY' THEN 'STRICT' " +
                        "WHEN 'AUTONOMOUS' THEN 'FULL' " +
                        "ELSE 'WORKSPACE_WRITE' END"
                )
            }
            // - 消息表：新增工具调用与附件记录
            db.execSQL("ALTER TABLE messages ADD COLUMN toolCalls TEXT NOT NULL DEFAULT '[]'")
            db.execSQL("ALTER TABLE messages ADD COLUMN attachments TEXT NOT NULL DEFAULT '[]'")
            // - 新增搜索配置表
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS search_configs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL,
                    provider TEXT NOT NULL,
                    endpoint TEXT NOT NULL,
                    apiKey TEXT NOT NULL DEFAULT '',
                    enabled INTEGER NOT NULL DEFAULT 1,
                    createdAt INTEGER NOT NULL
                )
                """.trimIndent()
            )
        }
    }

    // ---------------------------------------------------------------- Providers

    fun observeProviders(): Flow<List<ProviderEntity>> = observing {
        queryProviders()
    }

    suspend fun getProviders(): List<ProviderEntity> = io { queryProviders() }

    suspend fun getEnabledProviders(): List<ProviderEntity> =
        io { queryProviders().filter { it.enabled } }

    suspend fun getProvider(id: Long): ProviderEntity? =
        io { queryProviders().firstOrNull { it.id == id } }

    suspend fun upsertProvider(provider: ProviderEntity): Long = io {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("name", provider.name)
            put("type", provider.type)
            put("baseUrl", provider.baseUrl)
            put("apiKey", provider.apiKey)
            put("model", provider.model)
            put("models", provider.models)
            put("temperature", provider.temperature)
            put("maxTokens", provider.maxTokens)
            put("enabled", if (provider.enabled) 1 else 0)
            put("createdAt", provider.createdAt)
        }
        val id = if (provider.id == 0L) {
            db.insert("providers", null, values)
        } else {
            db.update("providers", values, "id = ?", arrayOf(provider.id.toString()))
            provider.id
        }
        notifyChanged()
        id
    }

    suspend fun deleteProvider(id: Long) = io {
        writableDatabase.delete("providers", "id = ?", arrayOf(id.toString()))
        notifyChanged()
    }

    private fun queryProviders(): List<ProviderEntity> {
        val list = mutableListOf<ProviderEntity>()
        readableDatabase.query("providers", null, null, null, null, null, "createdAt ASC")
            .use { c ->
                while (c.moveToNext()) {
                    list += ProviderEntity(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        name = c.getString(c.getColumnIndexOrThrow("name")),
                        type = c.getString(c.getColumnIndexOrThrow("type")),
                        baseUrl = c.getString(c.getColumnIndexOrThrow("baseUrl")),
                        apiKey = c.getString(c.getColumnIndexOrThrow("apiKey")),
                        model = c.getString(c.getColumnIndexOrThrow("model")),
                        models = c.getString(c.getColumnIndexOrThrow("models")),
                        temperature = c.getFloat(c.getColumnIndexOrThrow("temperature")),
                        maxTokens = c.getInt(c.getColumnIndexOrThrow("maxTokens")),
                        enabled = c.getInt(c.getColumnIndexOrThrow("enabled")) == 1,
                        createdAt = c.getLong(c.getColumnIndexOrThrow("createdAt"))
                    )
                }
            }
        return list
    }

    // ----------------------------------------------------------------- Sessions

    fun observeSessions(): Flow<List<SessionEntity>> = observing {
        querySessions()
    }

    suspend fun getSession(id: Long): SessionEntity? =
        io { querySessions().firstOrNull { it.id == id } }

    suspend fun insertSession(session: SessionEntity): Long = io {
        val values = ContentValues().apply {
            put("title", session.title)
            put("providerId", session.providerId)
            put("model", session.model)
            put("mode", session.mode)
            put("systemPrompt", session.systemPrompt)
            put("permissionLevel", session.permissionLevel)
            put("workspaceUri", session.workspaceUri)
            put("searchEnabled", if (session.searchEnabled) 1 else 0)
            put("pinned", if (session.pinned) 1 else 0)
            put("createdAt", session.createdAt)
            put("updatedAt", session.updatedAt)
        }
        val id = writableDatabase.insert("sessions", null, values)
        notifyChanged()
        id
    }

    suspend fun updateSession(session: SessionEntity) = io {
        val values = ContentValues().apply {
            put("title", session.title)
            put("providerId", session.providerId)
            put("model", session.model)
            put("mode", session.mode)
            put("systemPrompt", session.systemPrompt)
            put("permissionLevel", session.permissionLevel)
            put("workspaceUri", session.workspaceUri)
            put("searchEnabled", if (session.searchEnabled) 1 else 0)
            put("pinned", if (session.pinned) 1 else 0)
            put("updatedAt", session.updatedAt)
        }
        writableDatabase.update("sessions", values, "id = ?", arrayOf(session.id.toString()))
        notifyChanged()
    }

    suspend fun renameSession(id: Long, title: String) = io {
        val values = ContentValues().apply { put("title", title) }
        writableDatabase.update("sessions", values, "id = ?", arrayOf(id.toString()))
        notifyChanged()
    }

    suspend fun touchSession(id: Long, time: Long = System.currentTimeMillis()) = io {
        val values = ContentValues().apply { put("updatedAt", time) }
        writableDatabase.update("sessions", values, "id = ?", arrayOf(id.toString()))
        notifyChanged()
    }

    suspend fun setSessionPinned(id: Long, pinned: Boolean) = io {
        val values = ContentValues().apply { put("pinned", if (pinned) 1 else 0) }
        writableDatabase.update("sessions", values, "id = ?", arrayOf(id.toString()))
        notifyChanged()
    }

    suspend fun deleteSession(id: Long) = io {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("messages", "sessionId = ?", arrayOf(id.toString()))
            db.delete("logs", "sessionId = ?", arrayOf(id.toString()))
            db.delete("sessions", "id = ?", arrayOf(id.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        notifyChanged()
    }

    suspend fun deleteAllSessions() = io {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("messages", null, null)
            db.delete("logs", null, null)
            db.delete("sessions", null, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        notifyChanged()
    }

    private fun querySessions(): List<SessionEntity> {
        val list = mutableListOf<SessionEntity>()
        readableDatabase
            .query("sessions", null, null, null, null, null, "pinned DESC, updatedAt DESC")
            .use { c ->
                while (c.moveToNext()) {
                    list += SessionEntity(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        title = c.getString(c.getColumnIndexOrThrow("title")),
                        providerId = c.getLong(c.getColumnIndexOrThrow("providerId")),
                        model = c.getString(c.getColumnIndexOrThrow("model")),
                        mode = c.getString(c.getColumnIndexOrThrow("mode")),
                        systemPrompt = c.getString(c.getColumnIndexOrThrow("systemPrompt")),
                    permissionLevel = c.getString(c.getColumnIndexOrThrow("permissionLevel"))
                        ?: "STRICT",
                    workspaceUri = c.getString(c.getColumnIndexOrThrow("workspaceUri")),
                    searchEnabled = c.getInt(c.getColumnIndexOrThrow("searchEnabled")) == 1,
                    pinned = c.getInt(c.getColumnIndexOrThrow("pinned")) == 1,
                        createdAt = c.getLong(c.getColumnIndexOrThrow("createdAt")),
                        updatedAt = c.getLong(c.getColumnIndexOrThrow("updatedAt"))
                    )
                }
            }
        return list
    }

    // ----------------------------------------------------------------- Messages

    fun observeMessages(sessionId: Long): Flow<List<MessageEntity>> =
        revision.map { queryMessages(sessionId) }.flowOn(Dispatchers.IO)

    suspend fun getMessages(sessionId: Long): List<MessageEntity> = io { queryMessages(sessionId) }

    suspend fun insertMessage(message: MessageEntity): Long = io {
        val values = ContentValues().apply {
            put("sessionId", message.sessionId)
            put("role", message.role)
            put("content", message.content)
            put("reasoning", message.reasoning)
            put("toolCalls", message.toolCalls)
            put("attachments", message.attachments)
            put("createdAt", message.createdAt)
            put("promptTokens", message.promptTokens)
            put("completionTokens", message.completionTokens)
            put("latencyMs", message.latencyMs)
            put("error", if (message.error) 1 else 0)
        }
        val id = writableDatabase.insert("messages", null, values)
        notifyChanged()
        id
    }

    suspend fun updateMessage(message: MessageEntity) = io {
        val values = ContentValues().apply {
            put("content", message.content)
            put("reasoning", message.reasoning)
            put("toolCalls", message.toolCalls)
            put("attachments", message.attachments)
            put("promptTokens", message.promptTokens)
            put("completionTokens", message.completionTokens)
            put("latencyMs", message.latencyMs)
            put("error", if (message.error) 1 else 0)
        }
        writableDatabase.update("messages", values, "id = ?", arrayOf(message.id.toString()))
        notifyChanged()
    }

    suspend fun deleteMessage(id: Long) = io {
        writableDatabase.delete("messages", "id = ?", arrayOf(id.toString()))
        notifyChanged()
    }

    private fun queryMessages(sessionId: Long): List<MessageEntity> {
        val list = mutableListOf<MessageEntity>()
        readableDatabase.query(
            "messages", null, "sessionId = ?", arrayOf(sessionId.toString()),
            null, null, "createdAt ASC, id ASC"
        ).use { c ->
            while (c.moveToNext()) {
                list += MessageEntity(
                    id = c.getLong(c.getColumnIndexOrThrow("id")),
                    sessionId = c.getLong(c.getColumnIndexOrThrow("sessionId")),
                    role = c.getString(c.getColumnIndexOrThrow("role")),
                    content = c.getString(c.getColumnIndexOrThrow("content")),
                    reasoning = c.getString(c.getColumnIndexOrThrow("reasoning")) ?: "",
                    toolCalls = c.getString(c.getColumnIndexOrThrow("toolCalls")) ?: "[]",
                    attachments = c.getString(c.getColumnIndexOrThrow("attachments")) ?: "[]",
                    createdAt = c.getLong(c.getColumnIndexOrThrow("createdAt")),
                    promptTokens = c.getInt(c.getColumnIndexOrThrow("promptTokens")),
                    completionTokens = c.getInt(c.getColumnIndexOrThrow("completionTokens")),
                    latencyMs = c.getLong(c.getColumnIndexOrThrow("latencyMs")),
                    error = c.getInt(c.getColumnIndexOrThrow("error")) == 1
                )
            }
        }
        return list
    }

    // --------------------------------------------------------------------- Logs

    fun observeLogs(): Flow<List<LogEntity>> = revision.map { queryLogs(null) }.flowOn(Dispatchers.IO)

    fun observeLogs(sessionId: Long): Flow<List<LogEntity>> =
        revision.map { queryLogs(sessionId) }.flowOn(Dispatchers.IO)

    suspend fun getLogs(sessionId: Long? = null): List<LogEntity> = io { queryLogs(sessionId) }

    suspend fun insertLog(log: LogEntity): Long = io {
        val values = ContentValues().apply {
            put("sessionId", log.sessionId)
            put("providerName", log.providerName)
            put("providerType", log.providerType)
            put("model", log.model)
            put("mode", log.mode)
            put("requestPreview", log.requestPreview)
            put("responsePreview", log.responsePreview)
            put("promptTokens", log.promptTokens)
            put("completionTokens", log.completionTokens)
            put("latencyMs", log.latencyMs)
            put("status", log.status)
            put("errorMessage", log.errorMessage)
            put("createdAt", log.createdAt)
        }
        val id = writableDatabase.insert("logs", null, values)
        notifyChanged()
        id
    }

    suspend fun clearLogs() = io {
        writableDatabase.delete("logs", null, null)
        notifyChanged()
    }

    // ------------------------------------------------------------ SearchConfigs

    fun observeSearchConfigs(): Flow<List<SearchConfigEntity>> =
        observing { querySearchConfigs() }

    suspend fun getSearchConfigs(): List<SearchConfigEntity> = io { querySearchConfigs() }

    suspend fun getEnabledSearchConfig(): SearchConfigEntity? =
        io { querySearchConfigs().firstOrNull { it.enabled } }

    suspend fun upsertSearchConfig(config: SearchConfigEntity): Long = io {
        val values = ContentValues().apply {
            put("name", config.name)
            put("provider", config.provider)
            put("endpoint", config.endpoint)
            put("apiKey", config.apiKey)
            put("enabled", if (config.enabled) 1 else 0)
            put("createdAt", config.createdAt)
        }
        val id = if (config.id == 0L) {
            writableDatabase.insert("search_configs", null, values)
        } else {
            writableDatabase.update(
                "search_configs", values, "id = ?", arrayOf(config.id.toString())
            )
            config.id
        }
        notifyChanged()
        id
    }

    suspend fun deleteSearchConfig(id: Long) = io {
        writableDatabase.delete("search_configs", "id = ?", arrayOf(id.toString()))
        notifyChanged()
    }

    private fun querySearchConfigs(): List<SearchConfigEntity> {
        val list = mutableListOf<SearchConfigEntity>()
        readableDatabase
            .query("search_configs", null, null, null, null, null, "createdAt ASC")
            .use { c ->
                while (c.moveToNext()) {
                    list += SearchConfigEntity(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        name = c.getString(c.getColumnIndexOrThrow("name")),
                        provider = c.getString(c.getColumnIndexOrThrow("provider")),
                        endpoint = c.getString(c.getColumnIndexOrThrow("endpoint")),
                        apiKey = c.getString(c.getColumnIndexOrThrow("apiKey")) ?: "",
                        enabled = c.getInt(c.getColumnIndexOrThrow("enabled")) == 1,
                        createdAt = c.getLong(c.getColumnIndexOrThrow("createdAt"))
                    )
                }
            }
        return list
    }

    private fun queryLogs(sessionId: Long?): List<LogEntity> {
        val list = mutableListOf<LogEntity>()
        val selection = if (sessionId != null) "sessionId = ?" else null
        val args = if (sessionId != null) arrayOf(sessionId.toString()) else null
        readableDatabase.query(
            "logs", null, selection, args, null, null, "createdAt DESC"
        ).use { c ->
            while (c.moveToNext()) {
                list += LogEntity(
                    id = c.getLong(c.getColumnIndexOrThrow("id")),
                    sessionId = c.getLong(c.getColumnIndexOrThrow("sessionId")),
                    providerName = c.getString(c.getColumnIndexOrThrow("providerName")),
                    providerType = c.getString(c.getColumnIndexOrThrow("providerType")),
                    model = c.getString(c.getColumnIndexOrThrow("model")),
                    mode = c.getString(c.getColumnIndexOrThrow("mode")),
                    requestPreview = c.getString(c.getColumnIndexOrThrow("requestPreview")),
                    responsePreview = c.getString(c.getColumnIndexOrThrow("responsePreview")),
                    promptTokens = c.getInt(c.getColumnIndexOrThrow("promptTokens")),
                    completionTokens = c.getInt(c.getColumnIndexOrThrow("completionTokens")),
                    latencyMs = c.getLong(c.getColumnIndexOrThrow("latencyMs")),
                    status = c.getString(c.getColumnIndexOrThrow("status")),
                    errorMessage = c.getString(c.getColumnIndexOrThrow("errorMessage")),
                    createdAt = c.getLong(c.getColumnIndexOrThrow("createdAt"))
                )
            }
        }
        return list
    }

    // --------------------------------------------------------- PromptTemplates

    suspend fun getTemplates(): List<PromptTemplateEntity> = io { queryTemplates() }

    fun observeTemplates(): Flow<List<PromptTemplateEntity>> =
        revision.map { queryTemplates() }.flowOn(Dispatchers.IO)

    suspend fun insertTemplate(template: PromptTemplateEntity): Long = io {
        val values = ContentValues().apply {
            put("name", template.name)
            put("content", template.content)
            put("mode", template.mode)
            put("builtIn", if (template.builtIn) 1 else 0)
            put("createdAt", template.createdAt)
        }
        val id = writableDatabase.insert("prompt_templates", null, values)
        notifyChanged()
        id
    }

    suspend fun deleteTemplate(id: Long) = io {
        writableDatabase.delete("prompt_templates", "id = ?", arrayOf(id.toString()))
        notifyChanged()
    }

    suspend fun seedTemplatesIfEmpty() = io {
        val count = readableDatabase.rawQuery("SELECT COUNT(*) FROM prompt_templates", null)
            .use { if (it.moveToFirst()) it.getInt(0) else 0 }
        if (count == 0) {
            DefaultTemplates.ALL.forEach { t ->
                writableDatabase.insert("prompt_templates", null, ContentValues().apply {
                    put("name", t.first)
                    put("content", t.second)
                    put("mode", t.third)
                    put("builtIn", 1)
                    put("createdAt", System.currentTimeMillis())
                })
            }
            notifyChanged()
        }
    }

    private fun queryTemplates(): List<PromptTemplateEntity> {
        val list = mutableListOf<PromptTemplateEntity>()
        readableDatabase
            .query("prompt_templates", null, null, null, null, null, "builtIn DESC, createdAt ASC")
            .use { c ->
                while (c.moveToNext()) {
                    list += PromptTemplateEntity(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        name = c.getString(c.getColumnIndexOrThrow("name")),
                        content = c.getString(c.getColumnIndexOrThrow("content")),
                        mode = c.getString(c.getColumnIndexOrThrow("mode")),
                        builtIn = c.getInt(c.getColumnIndexOrThrow("builtIn")) == 1,
                        createdAt = c.getLong(c.getColumnIndexOrThrow("createdAt"))
                    )
                }
            }
        return list
    }

    // ------------------------------------------------------------------ Helpers

    private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }

    private fun <T> observing(query: () -> T): Flow<T> =
        revision.map { query() }.flowOn(Dispatchers.IO)

    companion object {
        private const val DB_NAME = "aiapi.db"
        private const val DB_VERSION = 3

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: AppDatabase(context).also { INSTANCE = it }
            }
    }
}
