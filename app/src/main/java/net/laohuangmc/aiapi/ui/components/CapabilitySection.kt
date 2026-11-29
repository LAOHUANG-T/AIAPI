package net.laohuangmc.aiapi.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import net.laohuangmc.aiapi.R
import net.laohuangmc.aiapi.capability.CapabilityState
import net.laohuangmc.aiapi.capability.ShellBackend
import net.laohuangmc.aiapi.ui.theme.AccentGreen

/**
 * 能力与权限状态区块。
 *
 * 如实展示 Root / Shizuku 的可用性，避免给用户错误预期：
 * - Root 可用 → 命令执行可用
 * - 仅 Shizuku → 文件读写可用，命令执行需 Root
 */
@Composable
fun CapabilitySection(
    state: CapabilityState,
    onRefresh: () -> Unit,
    onRequestShizuku: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surfaceContainer,
                MaterialTheme.shapes.medium
            )
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                MaterialTheme.shapes.medium
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Root
        CapabilityRow(
            label = stringResource(R.string.capability_root),
            value = if (state.rootGranted) {
                stringResource(R.string.capability_root_available)
            } else {
                stringResource(R.string.capability_root_unavailable)
            },
            available = state.rootGranted
        )

        // Shizuku
        CapabilityRow(
            label = stringResource(R.string.capability_shizuku),
            value = when {
                !state.shizukuInstalled -> stringResource(R.string.capability_shizuku_not_installed)
                state.shizukuGranted -> stringResource(R.string.capability_shizuku_available)
                else -> stringResource(R.string.capability_shizuku_unavailable)
            },
            available = state.shizukuGranted,
            action = if (state.shizukuInstalled && !state.shizukuGranted) {
                {
                    TextButton(onClick = onRequestShizuku) {
                        Text(
                            stringResource(R.string.capability_shizuku_request),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            } else {
                null
            }
        )

        Spacer(Modifier.height(2.dp))

        // 命令执行能力总结
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (state.canExecuteCommands) {
                        AccentGreen.copy(alpha = 0.12f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    RoundedCornerShape(7.dp)
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (state.canExecuteCommands) {
                    stringResource(R.string.capability_shell_ready)
                } else {
                    stringResource(R.string.capability_shell_unavailable)
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (state.canExecuteCommands) {
                    AccentGreen
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onRefresh) {
                Text(
                    stringResource(R.string.capability_refresh),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        // 说明：Shizuku 在本版本仅作状态展示
        if (state.shizukuGranted && state.backend == ShellBackend.NONE) {
            Text(
                text = "Shizuku 已连接：文件读写可用；命令执行需要 Root 权限。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CapabilityRow(
    label: String,
    value: String,
    available: Boolean,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(7.dp)
                .background(
                    if (available) AccentGreen else MaterialTheme.colorScheme.outline,
                    CircleShape
                )
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = if (available) {
                AccentGreen
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
        action?.invoke()
    }
}
