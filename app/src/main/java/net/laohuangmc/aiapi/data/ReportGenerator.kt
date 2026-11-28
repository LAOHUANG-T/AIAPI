package net.laohuangmc.aiapi.data

import android.content.Context
import net.laohuangmc.aiapi.R
import net.laohuangmc.aiapi.data.db.LogEntity
import net.laohuangmc.aiapi.data.db.SessionEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

/**
 * 将调用日志汇总为结构化的详细报告（Markdown / 纯文本）。
 *
 * 报告为纯文本产出，文案固定为英文（不经过资源解析），
 * 以保证导出的 Markdown 在任何语言环境下结构一致。
 */
object ReportGenerator {

    private val timeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

    fun buildMarkdown(
        logs: List<LogEntity>,
        sessions: List<SessionEntity>,
        title: String = "AI Call Analysis Report"
    ): String {
        val now = System.currentTimeMillis()
        val total = logs.size
        val success = logs.count { it.status == "SUCCESS" }
        val errors = logs.count { it.status == "ERROR" }
        val canceled = logs.count { it.status == "STREAM_CANCEL" }
        val totalPrompt = logs.sumOf { it.promptTokens }
        val totalCompletion = logs.sumOf { it.completionTokens }
        val avgLatency = if (total > 0) logs.sumOf { it.latencyMs } / total else 0
        val successRate = if (total > 0) success * 100.0 / total else 0.0

        return buildString {
            appendLine("# $title")
            appendLine()
            appendLine("> Generated at: ${timeFormat.format(Date(now))}")
            appendLine()

            appendLine("## 1. Overview")
            appendLine()
            appendLine("| Metric | Value |")
            appendLine("| --- | --- |")
            appendLine("| Total calls | $total |")
            appendLine("| Successful | $success |")
            appendLine("| Failed | $errors |")
            appendLine("| Cancelled | $canceled |")
            appendLine("| Success rate | ${"%.1f".format(successRate)}% |")
            appendLine("| Prompt tokens | $totalPrompt |")
            appendLine("| Completion tokens | $totalCompletion |")
            appendLine("| Total tokens | ${totalPrompt + totalCompletion} |")
            appendLine("| Average latency | ${avgLatency} ms |")
            appendLine()

            appendLine("## 2. By provider")
            appendLine()
            val byProvider = logs.groupBy { "${it.providerName} (${it.providerType})" }
            if (byProvider.isEmpty()) {
                appendLine("_No data_")
            } else {
                appendLine("| Provider | Calls | Success | Tokens | Avg latency |")
                appendLine("| --- | --- | --- | --- | --- |")
                byProvider.forEach { (name, items) ->
                    val tokens = items.sumOf { it.promptTokens + it.completionTokens }
                    val avg = items.sumOf { it.latencyMs } / items.size
                    appendLine("| $name | ${items.size} | ${items.count { it.status == "SUCCESS" }} | $tokens | ${avg} ms |")
                }
            }
            appendLine()

            appendLine("## 3. By model")
            appendLine()
            val byModel = logs.groupBy { it.model }
            if (byModel.isEmpty()) {
                appendLine("_No data_")
            } else {
                appendLine("| Model | Calls | Tokens | Avg latency |")
                appendLine("| --- | --- | --- | --- |")
                byModel.forEach { (model, items) ->
                    val tokens = items.sumOf { it.promptTokens + it.completionTokens }
                    val avg = items.sumOf { it.latencyMs } / items.size
                    appendLine("| $model | ${items.size} | $tokens | ${avg} ms |")
                }
            }
            appendLine()

            appendLine("## 4. By mode")
            appendLine()
            val byMode = logs.groupBy { it.mode }
            if (byMode.isEmpty()) {
                appendLine("_No data_")
            } else {
                appendLine("| Mode | Calls | Tokens | Avg latency |")
                appendLine("| --- | --- | --- | --- |")
                byMode.forEach { (mode, items) ->
                    val tokens = items.sumOf { it.promptTokens + it.completionTokens }
                    val avg = items.sumOf { it.latencyMs } / items.size
                    val label = if (mode == "WORK") "Work mode" else "Chat mode"
                    appendLine("| $label | ${items.size} | $tokens | ${avg} ms |")
                }
            }
            appendLine()

            if (errors > 0) {
                appendLine("## 5. Errors")
                appendLine()
                logs.filter { it.status == "ERROR" }.take(20).forEach { log ->
                    appendLine("- **${timeFormat.format(Date(log.createdAt))}** `[${log.providerName}/${log.model}]`")
                    appendLine("  - Error: ${log.errorMessage.ifBlank { "Unknown error" }}")
                    appendLine("  - Request: ${log.requestPreview.take(120)}")
                }
                appendLine()
            }

            appendLine("## 6. Call details (latest 30)")
            appendLine()
            val recent = logs.sortedByDescending { it.createdAt }.take(30)
            if (recent.isEmpty()) {
                appendLine("_No data_")
            } else {
                appendLine("| Time | Provider | Model | Status | Tokens | Latency |")
                appendLine("| --- | --- | --- | --- | --- | --- |")
                recent.forEach { log ->
                    val statusLabel = when (log.status) {
                        "SUCCESS" -> "✅ Success"
                        "ERROR" -> "❌ Failed"
                        else -> "⚪ Cancelled"
                    }
                    val tokens = log.promptTokens + log.completionTokens
                    appendLine(
                        "| ${timeFormat.format(Date(log.createdAt))} | ${log.providerName} | " +
                            "${log.model} | $statusLabel | $tokens | ${log.latencyMs} ms |"
                    )
                }
            }
            appendLine()

            appendLine("## 7. Conversations")
            appendLine()
            appendLine("| Conversations | Description |")
            appendLine("| --- | --- |")
            appendLine("| ${sessions.size} | Total retained conversations |")
            val workSessions = sessions.count { it.mode == "WORK" }
            appendLine("| $workSessions | of which in work mode |")
            appendLine()
            appendLine("---")
            appendLine()
            appendLine("_Generated automatically by AI API Client_")
        }
    }

    /**
     * 简化的单行摘要，用于列表展示。
     *
     * 该方法直接返回给 UI，因此通过 [context] 解析本地化字符串。
     */
    fun summaryLine(context: Context, logs: List<LogEntity>): String {
        if (logs.isEmpty()) return context.getString(R.string.logs_summary_empty)
        val success = logs.count { it.status == "SUCCESS" }
        val tokens = logs.sumOf { it.promptTokens + it.completionTokens }
        val avg = logs.sumOf { it.latencyMs } / logs.size
        val rate = (success * 100.0 / logs.size).roundToLong()
        return context.getString(
            R.string.logs_summary,
            logs.size,
            rate,
            tokens,
            avg
        )
    }
}
