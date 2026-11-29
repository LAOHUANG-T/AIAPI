package net.laohuangmc.aiapi.workspace

/**
 * 工作区中的一项文件或目录。
 *
 * @param name 显示名
 * @param relativePath 相对工作目录根的路径，根为 ""
 * @param isDirectory 是否为目录
 * @param size 文件大小（字节），目录为 0
 * @param lastModified 最后修改时间（毫秒）
 */
data class WorkspaceFile(
    val name: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val size: Long = 0L,
    val lastModified: Long = 0L
) {
    /** 便于回传给模型的单行描述。 */
    fun toModelLine(): String = buildString {
        if (isDirectory) append("[DIR]  ") else append("[FILE] ")
        append(relativePath.ifBlank { "." })
        if (!isDirectory) {
            append("  (")
            append(formatSize(size))
            append(")")
        }
    }

    private fun formatSize(bytes: Long): String = when {
        bytes < 1024 -> "${bytes}B"
        bytes < 1024 * 1024 -> "${bytes / 1024}KB"
        else -> String.format(java.util.Locale.US, "%.1fMB", bytes / 1024.0 / 1024.0)
    }
}

/**
 * 工作区操作结果。
 */
sealed interface WorkspaceResult<out T> {
    data class Success<T>(val value: T) : WorkspaceResult<T>
    data class Failure(val message: String) : WorkspaceResult<Nothing>
}

/** 读取文件的返回体。 */
data class ReadFileResult(
    val relativePath: String,
    val content: String,
    val truncated: Boolean,
    val size: Long,
    val isBinary: Boolean = false
)

/**
 * 工作区操作异常，统一携带可读的中文/英文原因。
 */
class WorkspaceException(message: String, cause: Throwable? = null) :
    Exception(message, cause)
