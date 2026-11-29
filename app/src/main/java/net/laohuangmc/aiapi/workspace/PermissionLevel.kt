package net.laohuangmc.aiapi.workspace

import androidx.annotation.StringRes
import net.laohuangmc.aiapi.R

/**
 * 工作区权限档位。
 *
 * 不同档位直接决定 AI 工具调用的放行策略，是「工作模式」安全边界的核心。
 */
enum class PermissionLevel(
    @StringRes val displayNameRes: Int,
    @StringRes val descriptionRes: Int,
    @StringRes val warningRes: Int
) {
    /** 严格限制：只读，任何写操作与命令执行都被拒绝。 */
    STRICT(
        R.string.perm_strict,
        R.string.perm_strict_desc,
        R.string.perm_strict_warning
    ),

    /** 工作区修改：可在工作目录内自由读写，命令执行需用户逐次确认。 */
    WORKSPACE_WRITE(
        R.string.perm_workspace,
        R.string.perm_workspace_desc,
        R.string.perm_workspace_warning
    ),

    /** 完全权限：不限路径读写，命令自动执行。风险最高。 */
    FULL(
        R.string.perm_full,
        R.string.perm_full_desc,
        R.string.perm_full_warning
    );

    /** 是否允许写入/修改文件。 */
    val canWrite: Boolean
        get() = this != STRICT

    /** 是否允许执行 shell 命令（是否为自动执行）。 */
    val canRunCommand: Boolean
        get() = this != STRICT

    /** 命令执行是否需要用户逐次确认。 */
    val requiresCommandApproval: Boolean
        get() = this == WORKSPACE_WRITE

    /** 文件访问是否被限制在工作目录内。 */
    val isWorkspaceScoped: Boolean
        get() = this != FULL

    companion object {
        fun fromName(name: String): PermissionLevel =
            entries.firstOrNull { it.name == name } ?: STRICT

        /** 所有需要用户二次确认的高危档位。 */
        fun requiresExplicitConsent(level: PermissionLevel): Boolean = level == FULL
    }
}

/**
 * 一次工具调用的放行结果。
 */
sealed interface ToolPolicy {
    /** 直接放行。 */
    data object Allow : ToolPolicy

    /** 拒绝执行，理由会作为工具结果回传给模型。 */
    data class Deny(val reason: String) : ToolPolicy

    /** 需要用户确认后才可执行。 */
    data class RequireApproval(val reason: String) : ToolPolicy
}

/**
 * 工具的风险类别，用于套用权限策略。
 */
enum class ToolRisk {
    /** 读取类：列目录、读文件、搜索、抓网页。 */
    READ,

    /** 写入类：写文件、建目录、删文件。 */
    WRITE,

    /** 执行类：运行 shell 命令。 */
    EXECUTE
}
