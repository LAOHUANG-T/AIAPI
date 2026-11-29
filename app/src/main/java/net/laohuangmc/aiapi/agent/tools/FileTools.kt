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
 * 列出目录内容。
 */
object ListFilesTool {
    private const val NAME = "list_files"

    fun tool(): RegisteredTool = RegisteredTool(
        definition = ToolDefinition(
            name = NAME,
            description = "List files and directories inside the workspace. " +
                "Use an empty path or '.' for the workspace root.",
            parameters = listOf(
                ToolParameter(
                    name = "path",
                    type = "string",
                    description = "Relative path of the directory. Empty for root.",
                    required = false
                )
            ),
            risk = ToolRisk.READ
        ),
        handler = ToolHandler { call, ctx -> run(call, ctx) }
    )

    private suspend fun run(call: ToolCall, ctx: ToolContext): ToolResult {
        val started = System.currentTimeMillis()
        val path = call.arguments().str("path") ?: ""
        val files = ctx.workspaceManager.listFiles(ctx.workspaceUri, path)

        val body = if (files.isEmpty()) {
            "(empty directory)"
        } else {
            files.joinToString("\n") { it.toModelLine() }
        }
        return ToolResult(
            callId = call.id,
            toolName = NAME,
            success = true,
            output = body,
            summary = "列出 ${files.size} 项",
            durationMs = System.currentTimeMillis() - started
        )
    }
}

/**
 * 读取文件内容。
 */
object ReadFileTool {
    private const val NAME = "read_file"

    fun tool(): RegisteredTool = RegisteredTool(
        definition = ToolDefinition(
            name = NAME,
            description = "Read the text content of a file in the workspace. " +
                "Binary files cannot be read this way.",
            parameters = listOf(
                ToolParameter(
                    name = "path",
                    type = "string",
                    description = "Relative path of the file."
                )
            ),
            risk = ToolRisk.READ
        ),
        handler = ToolHandler { call, ctx -> run(call, ctx) }
    )

    private suspend fun run(call: ToolCall, ctx: ToolContext): ToolResult {
        val started = System.currentTimeMillis()
        val path = call.arguments().str("path").orEmpty()
        if (path.isBlank()) {
            return fail(call, started, "path is required")
        }
        val result = ctx.workspaceManager.readFile(ctx.workspaceUri, path)

        val output = when {
            result.isBinary -> "This file appears to be binary and cannot be read as text."
            else -> buildString {
                appendLine("path: ${result.relativePath}")
                appendLine("size: ${result.size} bytes")
                if (result.truncated) {
                    appendLine("(content truncated)")
                }
                appendLine("---")
                append(result.content)
            }
        }
        return ToolResult(
            callId = call.id,
            toolName = NAME,
            success = true,
            output = output,
            summary = "读取 ${path}",
            durationMs = System.currentTimeMillis() - started
        )
    }

    private fun fail(call: ToolCall, started: Long, msg: String) = ToolResult(
        callId = call.id,
        toolName = NAME,
        success = false,
        output = msg,
        summary = msg,
        durationMs = System.currentTimeMillis() - started
    )
}

/**
 * 写入（覆盖）文件。
 */
object WriteFileTool {
    private const val NAME = "write_file"

    fun tool(): RegisteredTool = RegisteredTool(
        definition = ToolDefinition(
            name = NAME,
            description = "Create or overwrite a file in the workspace with the given content. " +
                "Parent directories are created automatically.",
            parameters = listOf(
                ToolParameter(
                    name = "path",
                    type = "string",
                    description = "Relative path of the file to write."
                ),
                ToolParameter(
                    name = "content",
                    type = "string",
                    description = "Full text content to write."
                )
            ),
            risk = ToolRisk.WRITE
        ),
        handler = ToolHandler { call, ctx -> run(call, ctx) }
    )

    private suspend fun run(call: ToolCall, ctx: ToolContext): ToolResult {
        val started = System.currentTimeMillis()
        val args = call.arguments()
        val path = args.str("path").orEmpty()
        val content = args.str("content").orEmpty()

        if (path.isBlank()) {
            return ToolResult(
                callId = call.id,
                toolName = NAME,
                success = false,
                output = "path is required",
                summary = "缺少 path",
                durationMs = System.currentTimeMillis() - started
            )
        }

        val written = ctx.workspaceManager.writeFile(ctx.workspaceUri, path, content)
        return ToolResult(
            callId = call.id,
            toolName = NAME,
            success = true,
            output = "Written ${content.length} chars to $written",
            summary = "写入 $written",
            durationMs = System.currentTimeMillis() - started
        )
    }
}

/**
 * 创建目录。
 */
object CreateDirTool {
    private const val NAME = "create_dir"

    fun tool(): RegisteredTool = RegisteredTool(
        definition = ToolDefinition(
            name = NAME,
            description = "Create a directory in the workspace, including parent directories.",
            parameters = listOf(
                ToolParameter(
                    name = "path",
                    type = "string",
                    description = "Relative path of the directory to create."
                )
            ),
            risk = ToolRisk.WRITE
        ),
        handler = ToolHandler { call, ctx -> run(call, ctx) }
    )

    private suspend fun run(call: ToolCall, ctx: ToolContext): ToolResult {
        val started = System.currentTimeMillis()
        val path = call.arguments().str("path").orEmpty()
        if (path.isBlank()) {
            return ToolResult(
                callId = call.id,
                toolName = NAME,
                success = false,
                output = "path is required",
                summary = "缺少 path",
                durationMs = System.currentTimeMillis() - started
            )
        }
        val created = ctx.workspaceManager.createDirectory(ctx.workspaceUri, path)
        return ToolResult(
            callId = call.id,
            toolName = NAME,
            success = true,
            output = "Directory created: $created",
            summary = "创建目录 $created",
            durationMs = System.currentTimeMillis() - started
        )
    }
}

/**
 * 删除文件或空目录。
 */
object DeleteFileTool {
    private const val NAME = "delete_file"

    fun tool(): RegisteredTool = RegisteredTool(
        definition = ToolDefinition(
            name = NAME,
            description = "Delete a file or an empty directory in the workspace. " +
                "This cannot be undone.",
            parameters = listOf(
                ToolParameter(
                    name = "path",
                    type = "string",
                    description = "Relative path to delete."
                )
            ),
            risk = ToolRisk.WRITE
        ),
        handler = ToolHandler { call, ctx -> run(call, ctx) }
    )

    private suspend fun run(call: ToolCall, ctx: ToolContext): ToolResult {
        val started = System.currentTimeMillis()
        val path = call.arguments().str("path").orEmpty()
        if (path.isBlank()) {
            return ToolResult(
                callId = call.id,
                toolName = NAME,
                success = false,
                output = "path is required",
                summary = "缺少 path",
                durationMs = System.currentTimeMillis() - started
            )
        }
        val deleted = ctx.workspaceManager.delete(ctx.workspaceUri, path)
        return ToolResult(
            callId = call.id,
            toolName = NAME,
            success = true,
            output = "Deleted: $deleted",
            summary = "删除 $deleted",
            durationMs = System.currentTimeMillis() - started
        )
    }
}
