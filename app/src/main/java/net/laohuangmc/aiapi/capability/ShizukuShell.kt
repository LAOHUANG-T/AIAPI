package net.laohuangmc.aiapi.capability

import android.content.Context
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

/**
 * Shizuku 能力检测与授权。
 *
 * ## 为什么这里没有命令执行方法
 *
 * 实测核对 `dev.rikka.shizuku:api:13.1.5` 的全部公开 API：
 * - `Shizuku.newProcess(...)` —— 已不存在
 * - `ShizukuRemoteProcess` —— 构造器包私有，外部无法创建
 * - `SystemServiceHelper` —— 仅能获取 Binder 系统服务，无法执行 shell
 * - `Shizuku.execCommand(...)` —— 不存在
 *
 * Shizuku 13 唯一能执行代码的途径是 `bindUserService()` + 自建 AIDL UserService，
 * 实现成本较高。本期采取的策略：
 * - **命令执行只走 Root**
 * - **Shizuku 仅用于状态展示与授权引导**，并在 UI 上如实告知用户
 * - 工作目录的文件读写完全基于 SAF，不依赖 Shizuku
 */
object ShizukuShell {

    private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

    /** Shizuku 是否已安装。 */
    fun isInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        true
    }.getOrDefault(false)

    /** Shizuku 服务是否已启动并可通信。 */
    fun isBinderAlive(): Boolean = runCatching {
        Shizuku.pingBinder()
    }.getOrDefault(false)

    /** 是否已获得 Shizuku 授权。 */
    fun isGranted(): Boolean = runCatching {
        if (!isBinderAlive()) return false
        if (Shizuku.isPreV11()) return true
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    /**
     * 请求 Shizuku 授权。
     * 会弹出 Shizuku 的系统授权对话框。
     */
    fun requestPermission(requestCode: Int = REQUEST_CODE) {
        runCatching {
            if (isBinderAlive() && !isGranted()) {
                Shizuku.requestPermission(requestCode)
            }
        }
    }

    const val REQUEST_CODE = 1001
}
