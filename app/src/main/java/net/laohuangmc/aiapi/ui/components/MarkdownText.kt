package net.laohuangmc.aiapi.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import net.laohuangmc.aiapi.ui.theme.MonoStyle

/**
 * 轻量 Markdown 渲染：支持标题、列表、代码块、行内代码、粗体、斜体。
 * 不引入额外依赖，保证构建轻量。
 */
@Composable
fun MarkdownText(
    text: String,
    modifier: Modifier = Modifier,
    baseColor: Color = MaterialTheme.colorScheme.onSurface
) {
    // 只解析一次 Markdown，文本不变则不会重复解析
    val blocks = remember(text) { parseBlocks(text) }
    // 配色取一次，避免每个 block 都重复访问 MaterialTheme
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val accent = MaterialTheme.colorScheme.primary
    Column(modifier) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Code -> CodeBlock(block.code, block.language)
                is MdBlock.Heading -> {
                    Text(
                        text = rememberedInline(block.text, codeBg, accent),
                        style = when (block.level) {
                            1 -> MaterialTheme.typography.headlineSmall
                            2 -> MaterialTheme.typography.titleLarge
                            else -> MaterialTheme.typography.titleMedium
                        },
                        color = baseColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)
                    )
                }
                is MdBlock.Bullet -> {
                    Row(
                        modifier = Modifier.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(14.dp)
                        )
                        Text(
                            text = rememberedInline(block.text, codeBg, accent),
                            style = MaterialTheme.typography.bodyLarge,
                            color = baseColor
                        )
                    }
                }
                is MdBlock.Numbered -> {
                    Row(
                        modifier = Modifier.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "${block.number}.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(22.dp)
                        )
                        Text(
                            text = rememberedInline(block.text, codeBg, accent),
                            style = MaterialTheme.typography.bodyLarge,
                            color = baseColor
                        )
                    }
                }
                is MdBlock.Quote -> {
                    Row(modifier = Modifier.padding(vertical = 4.dp)) {
                        Box(
                            Modifier
                                .width(3.dp)
                                .height(18.dp)
                                .background(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    RoundedCornerShape(2.dp)
                                )
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = rememberedInline(block.text, codeBg, accent),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontStyle = FontStyle.Italic
                        )
                    }
                }
                is MdBlock.Paragraph -> {
                    Text(
                        text = rememberedInline(block.text, codeBg, accent),
                        style = MaterialTheme.typography.bodyLarge,
                        color = baseColor,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
                MdBlock.Divider -> {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                }
            }
        }
    }
}

@Composable
private fun CodeBlock(code: String, language: String?) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .background(
                MaterialTheme.colorScheme.surfaceContainerLowest,
                RoundedCornerShape(8.dp)
            )
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(
                    MaterialTheme.colorScheme.surfaceContainerHigh,
                    RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                )
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = (language ?: "code").lowercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = code,
            style = MonoStyle,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(10.dp)
        )
    }
}

/**
 * 行内样式解析：`code`、**bold**、*italic*。
 *
 * 这里是纯函数（非 @Composable），避免每次重组都触发组合器开销；
 * 调用方用 remember 缓存结果，只有文本或配色变化时才重新解析。
 */
/**
 * 带缓存的 AnnotatedString 构建。
 *
 * 关键性能点：AnnotatedString 的构建（含正则外的逐字符扫描）是 CPU 密集的。
 * 流式输出时文本每帧都在变，但同一个 block 内的文本往往不变，
 * 因此用 (text, 色值) 作为 key 缓存，避免重复构建。
 */
@Composable
private fun rememberedInline(text: String, codeBg: Color, accent: Color): AnnotatedString =
    remember(text, codeBg, accent) { buildInline(text, codeBg, accent) }

private fun buildInline(text: String, codeBg: Color, accent: Color): AnnotatedString =
    buildAnnotatedString {
        var i = 0
        val buffer = StringBuilder()

        fun flush() {
            if (buffer.isNotEmpty()) {
                append(buffer.toString())
                buffer.clear()
            }
        }

        while (i < text.length) {
            val c = text[i]
            when {
                // 行内代码
                c == '`' -> {
                    val end = text.indexOf('`', i + 1)
                    if (end > i) {
                        flush()
                        withStyle(
                            SpanStyle(
                                fontFamily = FontFamily.Monospace,
                                background = codeBg,
                                color = accent
                            )
                        ) {
                            append(text.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        buffer.append(c); i++
                    }
                }
                // 粗体
                c == '*' && i + 1 < text.length && text[i + 1] == '*' -> {
                    val end = text.indexOf("**", i + 2)
                    if (end > i) {
                        flush()
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            append(text.substring(i + 2, end))
                        }
                        i = end + 2
                    } else {
                        buffer.append(c); i++
                    }
                }
                // 斜体
                c == '*' -> {
                    val end = text.indexOf('*', i + 1)
                    if (end > i) {
                        flush()
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            append(text.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        buffer.append(c); i++
                    }
                }
                else -> {
                    buffer.append(c)
                    i++
                }
            }
        }
        flush()
    }

// ------------------------------------------------------------------ 解析

private sealed interface MdBlock {
    data class Paragraph(val text: String) : MdBlock
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Bullet(val text: String) : MdBlock
    data class Numbered(val number: Int, val text: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Code(val code: String, val language: String?) : MdBlock
    data object Divider : MdBlock
}

private fun parseBlocks(input: String): List<MdBlock> {
    if (input.isBlank()) return emptyList()
    val blocks = mutableListOf<MdBlock>()
    val lines = input.lines()
    var i = 0
    val para = StringBuilder()

    fun flushPara() {
        if (para.isNotEmpty()) {
            blocks += MdBlock.Paragraph(para.toString().trim())
            para.clear()
        }
    }

    while (i < lines.size) {
        val raw = lines[i]
        val line = raw.trim()

        when {
            line.startsWith("```") -> {
                flushPara()
                val lang = line.removePrefix("```").trim().ifBlank { null }
                val code = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    code.appendLine(lines[i])
                    i++
                }
                blocks += MdBlock.Code(code.toString().trimEnd(), lang)
            }
            line.isEmpty() -> flushPara()
            line == "---" || line == "***" -> {
                flushPara(); blocks += MdBlock.Divider
            }
            line.startsWith("### ") -> {
                flushPara(); blocks += MdBlock.Heading(3, line.removePrefix("### "))
            }
            line.startsWith("## ") -> {
                flushPara(); blocks += MdBlock.Heading(2, line.removePrefix("## "))
            }
            line.startsWith("# ") -> {
                flushPara(); blocks += MdBlock.Heading(1, line.removePrefix("# "))
            }
            line.startsWith("> ") -> {
                flushPara(); blocks += MdBlock.Quote(line.removePrefix("> "))
            }
            line.startsWith("- ") || line.startsWith("* ") -> {
                flushPara(); blocks += MdBlock.Bullet(line.drop(2))
            }
            Regex("^\\d+\\.\\s+.*").matches(line) -> {
                flushPara()
                val num = line.substringBefore('.').toIntOrNull() ?: 1
                blocks += MdBlock.Numbered(num, line.substringAfter(". "))
            }
            else -> {
                if (para.isNotEmpty()) para.append('\n')
                para.append(line)
            }
        }
        i++
    }
    flushPara()
    return blocks
}

