package net.laohuangmc.aiapi.agent.tools

import net.laohuangmc.aiapi.agent.RegisteredTool
import net.laohuangmc.aiapi.agent.ToolCall
import net.laohuangmc.aiapi.agent.ToolContext
import net.laohuangmc.aiapi.agent.ToolDefinition
import net.laohuangmc.aiapi.agent.ToolHandler
import net.laohuangmc.aiapi.agent.ToolParameter
import net.laohuangmc.aiapi.agent.ToolResult
import net.laohuangmc.aiapi.network.int
import net.laohuangmc.aiapi.network.str
import net.laohuangmc.aiapi.search.SearchService
import net.laohuangmc.aiapi.workspace.ToolRisk

/**
 * 联网搜索。
 *
 * 依赖 ToolContext.searchService（SearchService 实例）与当前可用的搜索配置。
 */
object WebSearchTool {
    private const val NAME = "web_search"

    fun tool(): RegisteredTool = RegisteredTool(
        definition = ToolDefinition(
            name = NAME,
            description = "Search the web for current information. Returns titles, URLs and snippets. " +
                "Use this when the question involves recent facts, versions, or anything " +
                "you are not confident about.",
            parameters = listOf(
                ToolParameter(
                    name = "query",
                    type = "string",
                    description = "The search query."
                ),
                ToolParameter(
                    name = "count",
                    type = "integer",
                    description = "Number of results to return (1-10, default 5).",
                    required = false
                )
            ),
            risk = ToolRisk.READ
        ),
        handler = ToolHandler { call, ctx -> run(call, ctx) }
    )

    private suspend fun run(call: ToolCall, ctx: ToolContext): ToolResult {
        val started = System.currentTimeMillis()
        val args = call.arguments()
        val query = args.str("query").orEmpty()
        if (query.isBlank()) {
            return fail(call, started, "query is required")
        }

        val service = ctx.searchService
        if (service == null) {
            return fail(call, started, "Web search is not available in this build.")
        }
        val config = ctx.searchConfig
        if (config == null) {
            return fail(
                call,
                started,
                "No search provider configured. Please set one up in Config → Web search."
            )
        }

        val count = (args.int("count") ?: 5).coerceIn(1, 10)
        return runCatching { service.search(config, query, count) }
            .fold(
                onSuccess = { results ->
                    val body = if (results.isEmpty()) {
                        "No results found."
                    } else {
                        results.mapIndexed { i, r -> r.toModelLine(i + 1) }.joinToString("\n")
                    }
                    ToolResult(
                        callId = call.id,
                        toolName = NAME,
                        success = true,
                        output = body,
                        summary = "搜索 \u201c$query\u201d → ${results.size} 条",
                        durationMs = System.currentTimeMillis() - started
                    )
                },
                onFailure = { e ->
                    fail(call, started, "Search failed: ${e.message}")
                }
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
 * 抓取网页正文。
 */
object FetchUrlTool {
    private const val NAME = "fetch_url"

    fun tool(): RegisteredTool = RegisteredTool(
        definition = ToolDefinition(
            name = NAME,
            description = "Fetch a web page and return its readable text content. " +
                "Use after web_search to read the full content of a promising result.",
            parameters = listOf(
                ToolParameter(
                    name = "url",
                    type = "string",
                    description = "The absolute URL to fetch."
                )
            ),
            risk = ToolRisk.READ
        ),
        handler = ToolHandler { call, ctx -> run(call, ctx) }
    )

    private suspend fun run(call: ToolCall, ctx: ToolContext): ToolResult {
        val started = System.currentTimeMillis()
        val url = call.arguments().str("url").orEmpty()
        if (url.isBlank()) {
            return ToolResult(
                callId = call.id,
                toolName = NAME,
                success = false,
                output = "url is required",
                summary = "缺少 url",
                durationMs = System.currentTimeMillis() - started
            )
        }

        val service = ctx.searchService
            ?: return ToolResult(
                callId = call.id,
                toolName = NAME,
                success = false,
                output = "Web fetch is not available in this build.",
                summary = "不可用",
                durationMs = System.currentTimeMillis() - started
            )

        return runCatching { service.fetchUrl(url) }
            .fold(
                onSuccess = { text ->
                    ToolResult(
                        callId = call.id,
                        toolName = NAME,
                        success = true,
                        output = text,
                        summary = "抓取 ${extractHost(url)}",
                        durationMs = System.currentTimeMillis() - started
                    )
                },
                onFailure = { e ->
                    ToolResult(
                        callId = call.id,
                        toolName = NAME,
                        success = false,
                        output = "Fetch failed: ${e.message}",
                        summary = "抓取失败",
                        durationMs = System.currentTimeMillis() - started
                    )
                }
            )
    }

    private fun extractHost(url: String): String =
        runCatching { java.net.URI(url).host ?: url }.getOrDefault(url).take(40)
}
