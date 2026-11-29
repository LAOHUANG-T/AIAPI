package net.laohuangmc.aiapi.capability

/**
 * shell 命令的执行结果。
 *
 * @param stdout 标准输出
 * @param stderr 标准错误
 * @param exitCode 退出码，-1 表示执行环境不可用
 * @param truncated 输出是否因超长被截断
 */
data class ShellResult(
    val stdout: String,
    val stderr: String,
    val exitCode: Int,
    val truncated: Boolean = false
) {
    val isSuccess: Boolean get() = exitCode == 0

    /** 便于回传给模型的紧凑文本形式。 */
    fun toModelText(): String = buildString {
        appendLine("exitCode: $exitCode")
        if (stdout.isNotBlank()) {
            appendLine("--- stdout ---")
            appendLine(stdout)
        }
        if (stderr.isNotBlank()) {
            appendLine("--- stderr ---")
            appendLine(stderr)
        }
        if (truncated) {
            appendLine("(output truncated)")
        }
    }

    companion object {
        /** 执行环境不可用（无 Root 且无 Shizuku）。 */
        fun unavailable(reason: String): ShellResult =
            ShellResult(stdout = "", stderr = reason, exitCode = -1)

        /** 策略拒绝。 */
        fun denied(reason: String): ShellResult =
            ShellResult(stdout = "", stderr = reason, exitCode = -2)
    }
}

/**
 * shell 执行来源。
 */
enum class ShellBackend(val displayName: String) {
    ROOT("Root"),
    SHIZUKU("Shizuku"),
    NONE("Unavailable")
}

/**
 * 当前设备的命令执行能力快照。
 *
 * @param backend 实际生效的执行后端
 * @param rootGranted Root 是否已授权
 * @param shizukuInstalled 是否安装了 Shizuku
 * @param shizukuGranted Shizuku 是否已授权
 */
data class CapabilityState(
    val backend: ShellBackend,
    val rootGranted: Boolean,
    val shizukuInstalled: Boolean,
    val shizukuGranted: Boolean
) {
    val canExecuteCommands: Boolean get() = backend != ShellBackend.NONE

    companion object {
        val Unavailable = CapabilityState(
            backend = ShellBackend.NONE,
            rootGranted = false,
            shizukuInstalled = false,
            shizukuGranted = false
        )
    }
}
