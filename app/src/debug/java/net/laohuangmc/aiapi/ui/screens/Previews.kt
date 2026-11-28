package net.laohuangmc.aiapi.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import net.laohuangmc.aiapi.ui.components.Badge
import net.laohuangmc.aiapi.ui.components.EmptyState
import net.laohuangmc.aiapi.ui.components.InfoRow
import net.laohuangmc.aiapi.ui.components.MarkdownText
import net.laohuangmc.aiapi.ui.components.MetricTile
import net.laohuangmc.aiapi.ui.components.OutlineCard
import net.laohuangmc.aiapi.ui.components.ReasoningBlock
import net.laohuangmc.aiapi.ui.components.SectionHeader
import net.laohuangmc.aiapi.ui.icons.AppIcons
import net.laohuangmc.aiapi.ui.theme.AccentAmber
import net.laohuangmc.aiapi.ui.theme.AccentCyan
import net.laohuangmc.aiapi.ui.theme.AccentGreen
import net.laohuangmc.aiapi.ui.theme.AiApiTheme
import net.laohuangmc.aiapi.ui.theme.ProvideWindowLayout
import net.laohuangmc.aiapi.ui.theme.windowLayout

private const val SAMPLE_REASONING = """
用户想要一个 Android 的网络请求方案。

1. 先确认是否需要流式响应 —— 需要，因为要实时展示。
2. OkHttp 的 SSE 扩展适合这种场景。
3. 需要处理取消：Flow 的 callbackFlow + awaitClose。
4. 注意读取超时需设为 0，否则流式会被截断。

综合来看，OkHttp + okhttp-sse 是最轻量的选择。
"""

private const val SAMPLE_MD = """
## 方案概览

推荐使用 **Jetpack Compose** 构建界面，配合 `ViewModel` 管理状态。

1. 定义数据层接口
2. 实现网络请求
3. 接入 UI 状态

```kotlin
class Repo(val api: Api) {
    suspend fun load() = api.fetch()
}
```

> 注意：需要在清单中声明 INTERNET 权限。
"""

@Preview(name = "Markdown 渲染", widthDp = 380, heightDp = 480)
@Composable
private fun PreviewMarkdown() {
    AiApiTheme(darkTheme = true) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp)
        ) {
            MarkdownText(SAMPLE_MD)
        }
    }
}

@Preview(name = "日志统计卡片", widthDp = 380, heightDp = 420)
@Composable
private fun PreviewMetrics() {
    AiApiTheme(darkTheme = true) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionHeader("总览", subtitle = "累计调用统计", accentColor = AccentAmber)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("调用次数", "128", Modifier.weight(1f))
                MetricTile("成功率", "96.1%", Modifier.weight(1f), valueColor = AccentGreen)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Token 总量", "84,320", Modifier.weight(1f))
                MetricTile("平均耗时", "1420ms", Modifier.weight(1f))
            }
            OutlineCard {
                Column(Modifier.padding(13.dp)) {
                    Row {
                        Badge("成功", AccentGreen, filled = true)
                        Spacer(Modifier.width(7.dp))
                        Text(
                            "OpenAI 官方",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    InfoRow("模型", "gpt-4o")
                    InfoRow("耗时", "1280 ms")
                    InfoRow("Token", "312 → 842")
                }
            }
        }
    }
}

@Preview(name = "空状态", widthDp = 380, heightDp = 420)
@Composable
private fun PreviewEmpty() {
    AiApiTheme(darkTheme = true) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            EmptyState(
                icon = AppIcons.Assessment,
                title = "暂无调用日志",
                description = "发起对话后，这里会记录每次调用的耗时、Token 与状态",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Preview(name = "全宽内容预览", widthDp = 420, heightDp = 700)
@Composable
private fun PreviewCombined() {
    AiApiTheme(darkTheme = true) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionHeader("已配置端点", subtitle = "点击可编辑", accentColor = AccentCyan)
            OutlineCard(accentColor = AccentCyan) {
                Column(Modifier.padding(13.dp)) {
                    Text(
                        "OpenAI 官方",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    InfoRow("类型", "OPENAI")
                    InfoRow("模型", "gpt-4o")
                    InfoRow("API Key", "sk-pro••••••••4Xyz", mono = true)
                    InfoRow("温度 / Token", "0.7 / 2048")
                }
            }
            OutlineCard(accentColor = AccentAmber) {
                Column(Modifier.padding(13.dp)) {
                    Text(
                        "Claude",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    InfoRow("类型", "ANTHROPIC")
                    InfoRow("模型", "claude-sonnet-4-5")
                    InfoRow("API Key", "sk-ant••••••9Abc", mono = true)
                }
            }
        }
    }
}

@Preview(name = "思考过程（展开）", widthDp = 380, heightDp = 420)
@Composable
private fun PreviewReasoningExpanded() {
    AiApiTheme(darkTheme = true) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(14.dp)
        ) {
            ReasoningBlock(
                text = SAMPLE_REASONING,
                defaultExpanded = true
            )
            Spacer(Modifier.height(14.dp))
            MarkdownText(SAMPLE_MD)
        }
    }
}

@Preview(name = "思考过程（折叠）", widthDp = 380, heightDp = 180)
@Composable
private fun PreviewReasoningCollapsed() {
    AiApiTheme(darkTheme = true) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(14.dp)
        ) {
            ReasoningBlock(text = SAMPLE_REASONING, defaultExpanded = false)
        }
    }
}

@Preview(name = "思考过程（流式中）", widthDp = 380, heightDp = 260)
@Composable
private fun PreviewReasoningStreaming() {
    AiApiTheme(darkTheme = true) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(14.dp)
        ) {
            ReasoningBlock(text = SAMPLE_REASONING, streaming = true)
        }
    }
}

@Preview(name = "横屏气泡布局", widthDp = 780, heightDp = 400)
@Composable
private fun PreviewLandscapeBubbles() {
    AiApiTheme(darkTheme = true) {
        ProvideWindowLayout {
            val layout = windowLayout()
            Column(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(layout.contentPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "isWide=${layout.isWide} · isLandscape=${layout.isLandscape} · " +
                        "bubbleMax=${layout.bubbleMaxWidth.value.toInt()}dp",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Column(
                        Modifier
                            .width(layout.bubbleMaxWidth)
                            .background(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.shapes.medium
                            )
                            .padding(13.dp)
                    ) {
                        Text(
                            "用户在宽屏下的用户消息气泡，宽度自适应",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Column(
                    Modifier
                        .width(layout.bubbleMaxWidth)
                        .background(
                            MaterialTheme.colorScheme.surfaceContainer,
                            MaterialTheme.shapes.medium
                        )
                        .padding(13.dp)
                ) {
                    ReasoningBlock(text = SAMPLE_REASONING, defaultExpanded = false)
                    Spacer(Modifier.height(8.dp))
                    MarkdownText(SAMPLE_MD)
                }
            }
        }
    }
}
