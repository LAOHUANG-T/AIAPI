package net.laohuangmc.aiapi.capability

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 系统能力统一入口。
 *
 * 职责：
 * - 探测 Root / Shizuku 的可用性
 * - 命令执行路由（**只走 Root**，原因见 [ShizukuShell] 的文档说明）
 * - 把能力状态暴露为 StateFlow 供 UI 订阅
 *
 * 设计取舍：Shizuku 在本期仅作状态展示与授权引导，不承担命令执行。
 * 这样可以让 UI 如实反映能力边界，避免给用户「连上 Shizuku 就能跑命令」的错误预期。
 */
class CapabilityManager(private val context: Context) {

    private val _state = MutableStateFlow(CapabilityState.Unavailable)
    val state: StateFlow<CapabilityState> = _state.asStateFlow()

    @Volatile
    private var lastDetectAt = 0L

    /**
     * 刷新能力状态。
     *
     * @param force 是否强制重新探测（忽略缓存）
     */
    suspend fun refresh(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastDetectAt < CACHE_TTL_MS) return
        lastDetectAt = now

        val rootGranted = RootShell.isAvailable()
        val shizukuInstalled = ShizukuShell.isInstalled(context)
        val shizukuGranted = shizukuInstalled && ShizukuShell.isGranted()

        // 命令执行只认 Root
        val backend = if (rootGranted) ShellBackend.ROOT else ShellBackend.NONE

        _state.value = CapabilityState(
            backend = backend,
            rootGranted = rootGranted,
            shizukuInstalled = shizukuInstalled,
            shizukuGranted = shizukuGranted
        )
    }

    /**
     * 执行命令。仅 Root 可用。
     */
    suspend fun executeCommand(
        command: String,
        workDir: String? = null,
        timeoutMs: Long = 60_000L
    ): ShellResult {
        if (_state.value.backend == ShellBackend.NONE && lastDetectAt == 0L) {
            refresh(force = true)
        }

        return when (_state.value.backend) {
            ShellBackend.ROOT -> RootShell.execute(command, workDir, timeoutMs)
            else -> ShellResult.unavailable(
                "Command execution requires Root. Shizuku is detected as status only " +
                    "and does not provide shell execution in this version."
            )
        }
    }

    /** 触发 Shizuku 授权请求（仅用于状态展示的目的）。 */
    fun requestShizukuPermission() {
        ShizukuShell.requestPermission()
    }

    private companion object {
        const val CACHE_TTL_MS = 15_000L
    }
}
