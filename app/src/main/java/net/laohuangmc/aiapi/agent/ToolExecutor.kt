package net.laohuangmc.aiapi.agent

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.laohuangmc.aiapi.network.str
import net.laohuangmc.aiapi.workspace.PermissionLevel
import net.laohuangmc.aiapi.workspace.ToolPolicy
import net.laohuangmc.aiapi.workspace.ToolRisk

/**
 * 工具执行器：负责权限判定 + 审批拦截 + 实际执行。
 *
 * 权限策略（对应方案中的 Q2=B）：
 *
 * | 档位 | READ | WRITE | EXECUTE |
 * |------|------|-------|---------|
 * | STRICT | 允许 | 拒绝 | 拒绝 |
 * | WORKSPACE_WRITE | 允许 | 允许 | 需确认 |
 * | FULL | 允许 | 允许 | 允许 |
 */
class ToolExecutor(
    private val registry: ToolRegistry,
    /** 命令执行前的确认回调；返回 true 表示用户批准 */
    private val approvalHandler: (suspend (toolName: String, detail: String) -> Boolean)? = null
) {

    /**
     * 执行一批工具调用。串行执行以保持顺序，每完成一个立即回调。
     */
    suspend fun executeAll(
        calls: List<ToolCall>,
        context: ToolContext,
        onResult: (ToolResult) -> Unit = {}
    ): List<ToolResult> {
        val results = mutableListOf<ToolResult>()
        for (call in calls) {
            val result = execute(call, context)
            results += result
            onResult(result)
        }
        return results
    }

    /**
     * 执行单个工具调用。
     */
    suspend fun execute(call: ToolCall, context: ToolContext): ToolResult {
        val startedAt = System.currentTimeMillis()
        val tool = registry.find(call.name)
            ?: return deny(call, "Unknown tool: ${call.name}", startedAt)

        when (val policy = evaluatePolicy(tool.definition.risk, context.permissionLevel)) {
            is ToolPolicy.Deny -> return deny(call, policy.reason, startedAt)

            is ToolPolicy.RequireApproval -> {
                val approved = approvalHandler?.invoke(call.name, describe(call)) ?: false
                if (!approved) {
                    return deny(call, "User declined to run this command.", startedAt)
                }
            }

            ToolPolicy.Allow -> Unit
        }

        return withContext(Dispatchers.IO) {
            runCatching { tool.handler.execute(call, context) }
                .getOrElse { e ->
                    ToolResult(
                        callId = call.id,
                        toolName = call.name,
                        success = false,
                        output = "Tool error: ${e.message ?: e::class.simpleName}",
                        summary = "执行失败",
                        durationMs = System.currentTimeMillis() - startedAt
                    )
                }
        }
    }

    /**
     * 根据风险与权限档位计算策略。
     */
    fun evaluatePolicy(risk: ToolRisk, level: PermissionLevel): ToolPolicy =
        when (risk) {
            ToolRisk.READ -> ToolPolicy.Allow

            ToolRisk.WRITE -> if (level.canWrite) {
                ToolPolicy.Allow
            } else {
                ToolPolicy.Deny(
                    "Writing files is not permitted under ${level.name} permission. " +
                        "Ask the user to raise the permission level."
                )
            }

            ToolRisk.EXECUTE -> when {
                !level.canRunCommand -> ToolPolicy.Deny(
                    "Command execution is not permitted under ${level.name} permission."
                )
                level.requiresCommandApproval ->
                    ToolPolicy.RequireApproval("This command needs your confirmation.")
                else -> ToolPolicy.Allow
            }
        }

    private fun deny(call: ToolCall, reason: String, startedAt: Long) = ToolResult(
        callId = call.id,
        toolName = call.name,
        success = false,
        output = reason,
        summary = reason.take(60),
        durationMs = System.currentTimeMillis() - startedAt,
        denied = true
    )

    private fun describe(call: ToolCall): String {
        val args = call.arguments()
        return args.str("command")
            ?: args.str("path")
            ?: call.argumentsJson.take(120)
    }
}
