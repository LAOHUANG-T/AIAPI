package net.laohuangmc.aiapi.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import net.laohuangmc.aiapi.R
import net.laohuangmc.aiapi.ui.icons.AppIcons
import net.laohuangmc.aiapi.ui.theme.AccentAmber
import net.laohuangmc.aiapi.workspace.PermissionLevel

/**
 * 工作模式状态条：显示工作目录与当前权限档位。
 *
 * 「完全权限」档位以琥珀色高亮，持续提醒用户当前处于高危状态。
 */
@Composable
fun WorkspaceStatusBar(
    workspaceName: String?,
    permissionLevel: PermissionLevel,
    searchEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val isFull = permissionLevel == PermissionLevel.FULL
    val accent = if (isFull) AccentAmber else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (isFull) {
                    AccentAmber.copy(alpha = 0.1f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                RoundedCornerShape(0.dp)
            )
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = AppIcons.Description,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(12.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = workspaceName ?: stringResource(R.string.workspace_not_set),
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )

        Spacer(Modifier.width(10.dp))

        // 权限档位徽标
        Text(
            text = stringResource(permissionLevel.displayNameRes),
            style = MaterialTheme.typography.labelSmall,
            color = if (isFull) AccentAmber else MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )

        if (searchEnabled) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "· ${stringResource(R.string.search_section)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
