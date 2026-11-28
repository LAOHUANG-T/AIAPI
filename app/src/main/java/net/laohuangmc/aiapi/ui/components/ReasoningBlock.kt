package net.laohuangmc.aiapi.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import net.laohuangmc.aiapi.R
import net.laohuangmc.aiapi.ui.icons.AppIcons
import net.laohuangmc.aiapi.ui.theme.MonoStyle

/**
 * 可折叠的思考过程展示块。
 *
 * - 流式输出中自动展开，让用户看到推理进度
 * - 完成后默认折叠，点击标题栏可展开 / 收起
 * - 采用等宽字体与低饱和背景，与正文在视觉上明确区分
 *
 * @param text 累积的思考文本
 * @param streaming 是否仍在流式生成（生成中显示脉冲提示并自动展开）
 * @param defaultExpanded 初始是否展开
 */
@Composable
fun ReasoningBlock(
    text: String,
    modifier: Modifier = Modifier,
    streaming: Boolean = false,
    defaultExpanded: Boolean = false
) {
    // 用 rememberSaveable 记住用户手动切换后的状态
    var userToggled by rememberSaveable(text.isEmpty()) { mutableStateOf<Boolean?>(null) }
    val expanded = userToggled ?: (streaming || defaultExpanded)

    if (text.isBlank() && !streaming) return

    val pulse = rememberInfiniteTransition(label = "reasoningPulse")
    val pulseAlpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulseAlpha"
    )

    val accent = MaterialTheme.colorScheme.secondary
    val shape = RoundedCornerShape(9.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surfaceContainerLowest,
                shape
            )
            .border(1.dp, accent.copy(alpha = 0.32f), shape)
    ) {
        // 标题栏（点击折叠/展开）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { userToggled = !expanded }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = AppIcons.Psychology,
                contentDescription = null,
                tint = accent.copy(alpha = if (streaming) pulseAlpha else 1f),
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = stringResource(
                    if (streaming) R.string.reasoning_streaming else R.string.reasoning_title
                ),
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.width(7.dp))
            if (!expanded && text.isNotBlank()) {
                Text(
                    text = "…",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(R.string.reasoning_chars, text.length),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = if (expanded) {
                    AppIcons.ExpandLess
                } else {
                    AppIcons.ExpandMore
                },
                contentDescription = stringResource(
                    if (expanded) R.string.reasoning_collapse else R.string.reasoning_expand
                ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(140)) + expandVertically(tween(160)),
            exit = fadeOut(tween(100)) + shrinkVertically(tween(140))
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
            ) {
                Text(
                    text = text,
                    style = MonoStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState())
                )
            }
        }
    }
}
