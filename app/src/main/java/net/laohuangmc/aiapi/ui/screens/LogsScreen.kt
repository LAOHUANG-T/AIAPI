package net.laohuangmc.aiapi.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import net.laohuangmc.aiapi.R
import net.laohuangmc.aiapi.data.ReportGenerator
import net.laohuangmc.aiapi.data.db.LogEntity
import net.laohuangmc.aiapi.ui.components.Badge
import net.laohuangmc.aiapi.ui.components.EmptyState
import net.laohuangmc.aiapi.ui.components.HairLine
import net.laohuangmc.aiapi.ui.components.MarkdownText
import net.laohuangmc.aiapi.ui.components.MetricTile
import net.laohuangmc.aiapi.ui.components.OutlineCard
import net.laohuangmc.aiapi.ui.components.SectionHeader
import net.laohuangmc.aiapi.ui.icons.AppIcons
import net.laohuangmc.aiapi.ui.theme.AccentGreen
import net.laohuangmc.aiapi.ui.theme.AccentRed
import net.laohuangmc.aiapi.ui.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogsScreen(vm: MainViewModel) {
    val logs by vm.logs.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var report by remember { mutableStateOf<String?>(null) }
    var showReport by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    val total = logs.size
    val success = logs.count { it.status == "SUCCESS" }
    val tokens = logs.sumOf { it.promptTokens + it.completionTokens }
    val avgLatency = if (total > 0) logs.sumOf { it.latencyMs } / total else 0
    val successRate = if (total > 0) success * 100.0 / total else 0.0

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // 顶栏
        Column(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.logs_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        ReportGenerator.summaryLine(context, logs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        scope.launch {
                            report = vm.buildReport()
                            showReport = true
                        }
                    },
                    enabled = logs.isNotEmpty()
                ) {
                    Icon(
                        AppIcons.Description,
                        stringResource(R.string.logs_generate_report),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = { confirmClear = true },
                    enabled = logs.isNotEmpty()
                ) {
                    Icon(
                        AppIcons.Delete,
                        stringResource(R.string.logs_clear),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            HairLine()
        }

        if (logs.isEmpty()) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = AppIcons.Assessment,
                    title = stringResource(R.string.logs_empty_title),
                    description = stringResource(R.string.logs_empty_desc)
                )
            }
        } else {
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SectionHeader(
                        title = stringResource(R.string.logs_overview),
                        subtitle = stringResource(R.string.logs_overview_sub),
                        accentColor = MaterialTheme.colorScheme.tertiary
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricTile(
                                stringResource(R.string.logs_calls),
                                "$total",
                                Modifier.weight(1f)
                            )
                            MetricTile(
                                stringResource(R.string.logs_success_rate),
                                "${"%.1f".format(successRate)}%",
                                Modifier.weight(1f),
                                valueColor = if (successRate >= 90) AccentGreen else AccentRed
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricTile(
                                stringResource(R.string.logs_tokens),
                                "$tokens",
                                Modifier.weight(1f)
                            )
                            MetricTile(
                                stringResource(R.string.logs_avg_latency),
                                "${avgLatency}ms",
                                Modifier.weight(1f)
                            )
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(4.dp))
                    SectionHeader(
                        title = stringResource(R.string.logs_details),
                        subtitle = stringResource(R.string.logs_details_sub, logs.size)
                    )
                }

                items(logs, key = { it.id }) { log ->
                    LogCard(log)
                }

                item { Spacer(Modifier.height(8.dp)) }
            }
        }
    }

    if (showReport && report != null) {
        AlertDialog(
            onDismissRequest = { showReport = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = {
                Text(
                    stringResource(R.string.logs_report_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    MarkdownText(report!!)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_SUBJECT,
                                context.getString(R.string.logs_report_subject)
                            )
                            putExtra(Intent.EXTRA_TEXT, report)
                        }
                        context.startActivity(
                            Intent.createChooser(
                                intent,
                                context.getString(R.string.logs_share_report)
                            )
                        )
                    }
                ) {
                    Text(stringResource(R.string.common_share))
                }
            },
            dismissButton = {
                TextButton(onClick = { showReport = false }) {
                    Text(stringResource(R.string.common_close))
                }
            }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text(stringResource(R.string.logs_clear_title)) },
            text = { Text(stringResource(R.string.logs_clear_message)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.clearLogs()
                    confirmClear = false
                }) {
                    Text(
                        stringResource(R.string.common_clear),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
private fun LogCard(log: LogEntity) {
    val df = remember { SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()) }
    val statusColor = when (log.status) {
        "SUCCESS" -> AccentGreen
        "ERROR" -> AccentRed
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusLabel = stringResource(
        when (log.status) {
            "SUCCESS" -> R.string.logs_status_success
            "ERROR" -> R.string.logs_status_error
            else -> R.string.logs_status_cancelled
        }
    )

    OutlineCard {
        Column(Modifier.padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Badge(statusLabel, statusColor, filled = true)
                Spacer(Modifier.width(7.dp))
                Text(
                    text = log.providerName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = df.format(Date(log.createdAt)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = log.model,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${log.latencyMs}ms · ${log.promptTokens}→${log.completionTokens} tok",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(7.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(9.dp)
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.logs_request),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = log.requestPreview.ifBlank { "—" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3
                    )
                    if (log.status == "ERROR" && log.errorMessage.isNotBlank()) {
                        Spacer(Modifier.height(7.dp))
                        Text(
                            text = stringResource(
                                R.string.logs_error_prefix,
                                log.errorMessage
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = AccentRed,
                            maxLines = 4
                        )
                    }
                }
            }
        }
    }
}
