package net.laohuangmc.aiapi.agent.tools

import net.laohuangmc.aiapi.agent.RegisteredTool
import net.laohuangmc.aiapi.agent.ToolCall
import net.laohuangmc.aiapi.agent.ToolContext
import net.laohuangmc.aiapi.agent.ToolDefinition
import net.laohuangmc.aiapi.agent.ToolHandler
import net.laohuangmc.aiapi.agent.ToolParameter
import net.laohuangmc.aiapi.agent.ToolResult
import net.laohuangmc.aiapi.network.str
import net.laohuangmc.aiapi.workspace.ToolRisk

/**
 * 执行 shell 命令。
 *
 * 注意：命令执行只走 Root（Shizuku 在本版本仅作状态展示）。
 * 无 Root 时执行器会返回明确的不可用提示。
 */
object RunCommandTool {
    private const val NAME = "run_command"

    fun tool(): RegisteredTool = RegisteredTool(
        definition = ToolDefinition(
            name = NAME,
            description = "Execute a shell command on the device. " +
                "Requires Root access. Always explain what the command does before calling.",
            parameters = listOf(
                ToolParameter(
                    name = "command",
                    type = "string",
                    description = "The shell command to execute."
                ),
                ToolParameter(
                    name = "workdir",
                    type = "string",
                    description = "Optional absolute directory to run the command in.",
                    required = false
                )
            ),
            risk = ToolRisk.EXECUTE
        ),
        handler = ToolHandler { call, ctx -> run(call, ctx) }
    )

    private suspend fun run(call: ToolCall, ctx: ToolContext): ToolResult {
        val started = System.currentTimeMillis()
        val args = call.arguments()
        val command = args.str("command").orEmpty()
        val workDir = args.str("workdir")

        if (command.isBlank()) {
            return ToolResult(
                callId = call.id,
                toolName = NAME,
                success = false,
                output = "command is required",
                summary = "缺少 command",
                durationMs = System.currentTimeMillis() - started
            )
        }

        val result = ctx.capabilityManager.executeCommand(command, workDir)
        return ToolResult(
            callId = call.id,
            toolName = NAME,
            success = result.isSuccess,
            output = result.toModelText(),
            summary = if (result.isSuccess) "执行成功" else "执行失败 (exit ${result.exitCode})",
            durationMs = System.currentTimeMillis() - started
        )
    }
}
