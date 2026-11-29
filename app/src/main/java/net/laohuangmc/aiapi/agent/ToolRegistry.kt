package net.laohuangmc.aiapi.agent

import net.laohuangmc.aiapi.agent.tools.CreateDirTool
import net.laohuangmc.aiapi.agent.tools.DeleteFileTool
import net.laohuangmc.aiapi.agent.tools.FetchUrlTool
import net.laohuangmc.aiapi.agent.tools.ListFilesTool
import net.laohuangmc.aiapi.agent.tools.ReadFileTool
import net.laohuangmc.aiapi.agent.tools.RunCommandTool
import net.laohuangmc.aiapi.agent.tools.WebSearchTool
import net.laohuangmc.aiapi.agent.tools.WriteFileTool
import net.laohuangmc.aiapi.workspace.PermissionLevel

/**
 * 工具注册表。
 *
 * 根据会话能力动态组装可用工具集：
 * - 严格限制：只暴露读文件与搜索类工具
 * - 工作区修改：额外暴露写文件类工具
 * - 完全权限：再额外暴露命令执行
 *
 * 只把「当前可用」的工具告诉模型，可以从源头减少无效调用。
 */
class ToolRegistry(
    private val tools: List<RegisteredTool> = defaultTools()
) {

    fun find(name: String): RegisteredTool? = tools.firstOrNull { it.definition.name == name }

    fun all(): List<RegisteredTool> = tools

    /**
     * 按权限档位与搜索开关筛选可用工具。
     */
    fun availableFor(
        permissionLevel: PermissionLevel,
        searchEnabled: Boolean
    ): List<RegisteredTool> = tools.filter { tool ->
        when (tool.definition.risk) {
            net.laohuangmc.aiapi.workspace.ToolRisk.READ -> {
                // 搜索类工具只在启用搜索时暴露
                if (tool.definition.name.startsWith("web_") || tool.definition.name == "fetch_url") {
                    searchEnabled
                } else {
                    true
                }
            }
            net.laohuangmc.aiapi.workspace.ToolRisk.WRITE -> permissionLevel.canWrite
            net.laohuangmc.aiapi.workspace.ToolRisk.EXECUTE -> permissionLevel.canRunCommand
        }
    }

    companion object {
        private fun defaultTools(): List<RegisteredTool> = listOf(
            ListFilesTool.tool(),
            ReadFileTool.tool(),
            WriteFileTool.tool(),
            CreateDirTool.tool(),
            DeleteFileTool.tool(),
            RunCommandTool.tool(),
            WebSearchTool.tool(),
            FetchUrlTool.tool()
        )
    }
}
