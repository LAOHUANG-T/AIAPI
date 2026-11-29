package net.laohuangmc.aiapi.workspace

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets

/**
 * 工作区文件管理器。
 *
 * 基于 SAF（Storage Access Framework）访问用户选择的真实目录。
 * 所有文件操作都在 IO 线程执行，并做路径穿越防护。
 *
 * ## 安全边界
 * - 拒绝包含 `..` 的路径
 * - `PermissionLevel.FULL` 之外，所有路径必须落在工作根目录内
 * - 自动创建中间目录（写入深层路径时）
 */
class WorkspaceManager(private val context: Context) {

    // ---------------------------------------------------------------- 目录选择

    /**
     * 构造选择工作目录的 Intent。
     * 调用方需要用 `registerForActivityResult(OpenDocumentTree())` 处理结果。
     */
    fun createPickDirectoryIntent(): Intent =
        Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
        }

    /**
     * 持久化目录授权，使应用重启后仍可访问。
     */
    fun persistPermission(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
    }

    /**
     * 检查目录 URI 是否仍可用。
     */
    fun isAccessible(uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        return runCatching {
            val uri = Uri.parse(uriString)
            DocumentFile.fromTreeUri(context, uri)?.canRead() == true
        }.getOrDefault(false)
    }

    /**
     * 获取目录的显示名称，用于 UI 状态条。
     */
    fun displayName(uriString: String?): String? {
        if (uriString.isNullOrBlank()) return null
        return runCatching {
            DocumentFile.fromTreeUri(context, Uri.parse(uriString))?.name
        }.getOrNull()
    }

    private fun rootOf(workspaceUri: String?): DocumentFile {
        if (workspaceUri.isNullOrBlank()) {
            throw WorkspaceException("No workspace folder configured")
        }
        if (!isAccessible(workspaceUri)) {
            throw WorkspaceException("Workspace permission expired. Please select the folder again.")
        }
        return DocumentFile.fromTreeUri(context, Uri.parse(workspaceUri))
            ?: throw WorkspaceException("Cannot open workspace folder")
    }

    // ---------------------------------------------------------------- 路径解析

    /**
     * 把相对路径解析为 DocumentFile。
     *
     * @param path 相对路径，空或 "." 表示根
     * @param createParents 是否自动创建中间目录
     */
    private fun resolve(
        workspaceUri: String?,
        path: String,
        createParents: Boolean = false
    ): DocumentFile {
        val root = rootOf(workspaceUri)
        val normalized = normalize(path)
        if (normalized.isEmpty()) return root

        var current = root
        val segments = normalized.split('/').filter { it.isNotEmpty() }
        segments.forEach { segment ->
            val existing = current.findFile(segment)
            current = when {
                existing != null -> existing
                createParents -> current.createDirectory(segment)
                    ?: throw WorkspaceException("Cannot create directory: $segment")
                else -> throw WorkspaceException("Path not found: $path")
            }
        }
        return current
    }

    /**
     * 规范化相对路径，并拒绝穿越。
     */
    private fun normalize(path: String): String {
        val trimmed = path.trim().replace('\\', '/')
        if (trimmed.isEmpty() || trimmed == "." || trimmed == "/") return ""
        val segments = trimmed.split('/')
        if (segments.any { it == ".." }) {
            throw WorkspaceException("Path traversal is not allowed: $path")
        }
        return segments.filter { it.isNotEmpty() && it != "." }.joinToString("/")
    }

    // ---------------------------------------------------------------- 列表

    /**
     * 列出目录内容。
     */
    suspend fun listFiles(
        workspaceUri: String?,
        path: String = ""
    ): List<WorkspaceFile> = withContext(Dispatchers.IO) {
        val normalized = normalize(path)
        val dir = if (normalized.isEmpty()) rootOf(workspaceUri) else resolve(workspaceUri, normalized)
        if (!dir.isDirectory) {
            throw WorkspaceException("Not a directory: $path")
        }
        dir.listFiles()
            .sortedWith(compareByDescending<DocumentFile> { it.isDirectory }.thenBy { it.name })
            .map { file ->
                WorkspaceFile(
                    name = file.name ?: "(unnamed)",
                    relativePath = if (normalized.isEmpty()) {
                        file.name ?: ""
                    } else {
                        "$normalized/${file.name}"
                    },
                    isDirectory = file.isDirectory,
                    size = file.length(),
                    lastModified = file.lastModified()
                )
            }
    }

    // ---------------------------------------------------------------- 读取

    /**
     * 读取文本文件。
     *
     * @param maxChars 最大字符数，超出截断
     */
    suspend fun readFile(
        workspaceUri: String?,
        path: String,
        maxChars: Int = DEFAULT_MAX_READ_CHARS
    ): ReadFileResult = withContext(Dispatchers.IO) {
        val file = resolve(workspaceUri, path)
        if (!file.isFile) throw WorkspaceException("Not a file: $path")

        val size = file.length()
        if (size > MAX_FILE_BYTES) {
            throw WorkspaceException(
                "File too large (${size / 1024 / 1024}MB). Limit is ${MAX_FILE_BYTES / 1024 / 1024}MB."
            )
        }

        val bytes = context.contentResolver.openInputStream(file.uri)?.use { it.readBytes() }
            ?: throw WorkspaceException("Cannot open file: $path")

        // 二进制探测：含 \u0000 视为二进制
        if (bytes.take(512).any { it == 0.toByte() }) {
            return@withContext ReadFileResult(
                relativePath = path,
                content = "",
                truncated = false,
                size = size,
                isBinary = true
            )
        }

        val decoded = decodeText(bytes)
        val truncated = decoded.length > maxChars
        ReadFileResult(
            relativePath = path,
            content = if (truncated) decoded.take(maxChars) else decoded,
            truncated = truncated,
            size = size
        )
    }

    /**
     * 文本解码：优先 UTF-8，失败回退 GBK。
     */
    private fun decodeText(bytes: ByteArray): String {
        return runCatching {
            val decoder = StandardCharsets.UTF_8.newDecoder()
            decoder.decode(java.nio.ByteBuffer.wrap(bytes)).toString()
        }.getOrElse {
            runCatching { String(bytes, charset("GBK")) }
                .getOrElse { String(bytes, StandardCharsets.ISO_8859_1) }
        }
    }

    // ---------------------------------------------------------------- 写入

    /**
     * 写入（覆盖）文件，自动创建缺失的中间目录。
     */
    suspend fun writeFile(
        workspaceUri: String?,
        path: String,
        content: String
    ): String = withContext(Dispatchers.IO) {
        val normalized = normalize(path)
        if (normalized.isEmpty()) throw WorkspaceException("Invalid file path")

        val segments = normalized.split('/')
        val fileName = segments.last()
        val parentPath = segments.dropLast(1).joinToString("/")

        val parent = if (parentPath.isEmpty()) {
            rootOf(workspaceUri)
        } else {
            ensureDirectory(workspaceUri, parentPath)
        }

        val existing = parent.findFile(fileName)
        val target = when {
            existing == null -> parent.createFile(guessMimeType(fileName), fileName)
                ?: throw WorkspaceException("Cannot create file: $normalized")
            existing.isDirectory -> throw WorkspaceException("Path is a directory: $normalized")
            else -> existing
        }

        context.contentResolver.openOutputStream(target.uri, "wt")?.use { out ->
            out.write(content.toByteArray(StandardCharsets.UTF_8))
        } ?: throw WorkspaceException("Cannot write file: $normalized")

        normalized
    }

    /**
     * 追加内容到文件末尾。
     */
    suspend fun appendFile(
        workspaceUri: String?,
        path: String,
        content: String
    ): String = withContext(Dispatchers.IO) {
        val file = runCatching { resolve(workspaceUri, path) }.getOrNull()
        if (file == null) {
            return@withContext writeFile(workspaceUri, path, content)
        }
        context.contentResolver.openOutputStream(file.uri, "wa")?.use { out ->
            out.write(content.toByteArray(StandardCharsets.UTF_8))
        } ?: throw WorkspaceException("Cannot append to file: $path")
        path
    }

    // ---------------------------------------------------------------- 目录操作

    /**
     * 确保目录存在，不存在则递归创建。
     */
    suspend fun ensureDirectory(workspaceUri: String?, path: String): DocumentFile =
        withContext(Dispatchers.IO) {
            var current = rootOf(workspaceUri)
            val normalized = normalize(path)
            if (normalized.isEmpty()) return@withContext current

            normalized.split('/').filter { it.isNotEmpty() }.forEach { segment ->
                val existing = current.findFile(segment)
                current = when {
                    existing != null && existing.isDirectory -> existing
                    existing != null -> throw WorkspaceException("Not a directory: $segment")
                    else -> current.createDirectory(segment)
                        ?: throw WorkspaceException("Cannot create directory: $segment")
                }
            }
            current
        }

    /**
     * 创建目录（返回相对路径）。
     */
    suspend fun createDirectory(workspaceUri: String?, path: String): String =
        withContext(Dispatchers.IO) {
            ensureDirectory(workspaceUri, path)
            normalize(path)
        }

    // ---------------------------------------------------------------- 删除

    /**
     * 删除文件或空目录。
     */
    suspend fun delete(workspaceUri: String?, path: String): String =
        withContext(Dispatchers.IO) {
            val file = resolve(workspaceUri, path)
            if (file.isDirectory && (file.listFiles().isNotEmpty())) {
                throw WorkspaceException("Directory is not empty: $path")
            }
            if (!file.delete()) {
                throw WorkspaceException("Cannot delete: $path")
            }
            normalize(path)
        }

    // ---------------------------------------------------------------- 辅助

    private fun guessMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "txt", "md", "log" -> "text/plain"
            "json" -> "application/json"
            "xml" -> "text/xml"
            "html", "htm" -> "text/html"
            "css" -> "text/css"
            "js" -> "application/javascript"
            "py" -> "text/x-python"
            "java" -> "text/x-java"
            "c", "cpp", "h" -> "text/x-c"
            "sh" -> "text/x-sh"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "svg" -> "image/svg+xml"
            else -> "application/octet-stream"
        }
    }

    /** 打开文件的输入流（供解析器使用）。 */
    suspend fun openInput(workspaceUri: String?, path: String): InputStream =
        withContext(Dispatchers.IO) {
            val file = resolve(workspaceUri, path)
            context.contentResolver.openInputStream(file.uri)
                ?: throw WorkspaceException("Cannot open: $path")
        }

    /** 打开文件的输出流。 */
    suspend fun openOutput(workspaceUri: String?, path: String): OutputStream =
        withContext(Dispatchers.IO) {
            val file = resolve(workspaceUri, path)
            context.contentResolver.openOutputStream(file.uri, "wt")
                ?: throw WorkspaceException("Cannot write: $path")
        }

    companion object {
        const val DEFAULT_MAX_READ_CHARS = 60_000
        const val MAX_FILE_BYTES = 10L * 1024 * 1024
    }
}
