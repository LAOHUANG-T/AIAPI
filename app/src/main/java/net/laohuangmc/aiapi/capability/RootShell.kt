package net.laohuangmc.aiapi.capability

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * 通过 `su` 执行命令。
 *
 * 注意：这里不缓存授权状态——`su` 是否放行由设备上的 root 管理器决定，
 * 非 root 设备会直接失败（command not found 或 permission denied），因此检测成本很低。
 */
object RootShell {

    /** 单次命令的输出上限，防止 `cat` 大文件把内存打爆。 */
    private const val MAX_OUTPUT_CHARS = 120_000

    /** 命令执行超时。 */
    private const val TIMEOUT_MS = 60_000L

    /**
     * 探测是否有可用的 root。
     * 执行 `su -c id` 并检查输出是否包含 uid=0。
     */
    suspend fun isAvailable(): Boolean = withContext(Dispatchers.IO) {
        val result = runInternal("id", timeoutMs = 8_000L)
        result.isSuccess && result.stdout.contains("uid=0")
    }

    /**
     * 以 root 身份执行命令。
     *
     * @param command 待执行的 shell 命令（会作为 `su -c` 的参数传入）
     * @param workDir 可选的工作目录，命令会先 cd 过去
     */
    suspend fun execute(
        command: String,
        workDir: String? = null,
        timeoutMs: Long = TIMEOUT_MS
    ): ShellResult = withContext(Dispatchers.IO) {
        val fullCommand = if (workDir.isNullOrBlank()) {
            command
        } else {
            "cd ${shellQuote(workDir)} && $command"
        }
        runInternal(fullCommand, timeoutMs)
    }

    // ------------------------------------------------------------------ 内部

    private fun runInternal(command: String, timeoutMs: Long): ShellResult {
        return runCatching {
            val process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(false)
                .start()

            val stdout = StringBuilder()
            val stderr = StringBuilder()
            var truncated = false

            // 读取线程：避免管道缓冲区写满导致进程阻塞
            val outThread = Thread {
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    val buf = CharArray(4096)
                    var total = 0
                    while (true) {
                        val n = reader.read(buf)
                        if (n < 0) break
                        if (total >= MAX_OUTPUT_CHARS) {
                            truncated = true
                            break
                        }
                        stdout.append(buf, 0, n)
                        total += n
                    }
                }
            }
            val errThread = Thread {
                BufferedReader(InputStreamReader(process.errorStream)).use { reader ->
                    val buf = CharArray(2048)
                    var total = 0
                    while (true) {
                        val n = reader.read(buf)
                        if (n < 0) break
                        if (total >= 16_000) break
                        stderr.append(buf, 0, n)
                        total += n
                    }
                }
            }
            outThread.start()
            errThread.start()

            val finished = process.waitFor(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroy()
                outThread.interrupt()
                errThread.interrupt()
                return ShellResult(
                    stdout = stdout.toString(),
                    stderr = "Command timed out after ${timeoutMs}ms",
                    exitCode = -3
                )
            }
            outThread.join(2_000)
            errThread.join(2_000)

            ShellResult(
                stdout = stdout.toString().trim(),
                stderr = stderr.toString().trim(),
                exitCode = process.exitValue(),
                truncated = truncated
            )
        }.getOrElse { e ->
            ShellResult(
                stdout = "",
                stderr = "Root execution failed: ${e.message ?: e::class.simpleName}",
                exitCode = -1
            )
        }
    }

    /** 简单的 shell 单引号转义。 */
    private fun shellQuote(value: String): String =
        "'" + value.replace("'", "'\\''") + "'"
}
