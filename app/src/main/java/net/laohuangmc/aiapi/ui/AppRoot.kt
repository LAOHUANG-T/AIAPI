package net.laohuangmc.aiapi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import net.laohuangmc.aiapi.R
import net.laohuangmc.aiapi.ui.components.HairLine
import net.laohuangmc.aiapi.ui.icons.AppIcons
import net.laohuangmc.aiapi.ui.screens.ChatScreen
import net.laohuangmc.aiapi.ui.screens.LogsScreen
import net.laohuangmc.aiapi.ui.screens.SettingsScreen
import net.laohuangmc.aiapi.ui.theme.ProvideWindowLayout
import net.laohuangmc.aiapi.ui.theme.windowLayout
import net.laohuangmc.aiapi.ui.viewmodel.MainViewModel

private enum class Tab(val labelRes: Int, val icon: ImageVector) {
    CHAT(R.string.nav_chat, AppIcons.ChatBubbleOutline),
    LOGS(R.string.nav_logs, AppIcons.BarChart),
    SETTINGS(R.string.nav_settings, AppIcons.Tune)
}

@Composable
fun AppRoot(vm: MainViewModel) {
    ProvideWindowLayout {
        AppRootContent(vm)
    }
}

@Composable
private fun AppRootContent(vm: MainViewModel) {
    var tab by rememberSaveable { mutableStateOf(Tab.CHAT) }

    val errorMessage by vm.errorMessage.collectAsState()
    val notice by vm.notice.collectAsState()
    val layout = windowLayout()

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (layout.isWide) {
            // 宽屏 / 横屏：侧边导航，避免底部栏占用宝贵的高度空间
            Row(Modifier.fillMaxSize()) {
                SideNavBar(
                    current = tab,
                    onSelect = { tab = it },
                    modifier = Modifier.windowInsetsPadding(WindowInsets.systemBars)
                )
                HairLine(Modifier.width(1.dp).fillMaxHeight())
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    TabContent(tab, vm)
                }
            }
        } else {
            // 窄屏 / 竖屏：底部导航
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets(0)
                    ) {
                        Tab.entries.forEach { item ->
                            val label = stringResource(item.labelRes)
                            NavigationBarItem(
                                selected = tab == item,
                                onClick = { tab = item },
                                icon = {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = label,
                                        modifier = Modifier.size(21.dp)
                                    )
                                },
                                label = {
                                    Text(label, style = MaterialTheme.typography.labelMedium)
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            ) { padding ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    TabContent(tab, vm)
                }
            }
        }

        // 全局消息提示
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            errorMessage?.let { msg ->
                ToastBar(message = msg, isError = true) { vm.clearError() }
                Spacer(Modifier.size(8.dp))
            }
            notice?.let { msg ->
                ToastBar(message = msg, isError = false) { vm.clearNotice() }
            }
        }
    }
}

@Composable
private fun TabContent(tab: Tab, vm: MainViewModel) {
    // 性能优化：原先用 AnimatedContent 做淡入淡出，切换期间会同时组合新旧两个页面，
    // 在低端设备上造成 2 倍开销与明显卡顿。这里改为直接切换（无过渡动画）。
    Box(Modifier.fillMaxSize()) {
        when (tab) {
            Tab.CHAT -> ChatScreen(vm)
            Tab.LOGS -> LogsScreen(vm)
            Tab.SETTINGS -> SettingsScreen(vm)
        }
    }
}

@Composable
private fun ToastBar(message: String, isError: Boolean, onDismiss: () -> Unit) {
    val container = if (isError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val content = if (isError) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .background(container, MaterialTheme.shapes.small)
            .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = content,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = stringResource(R.string.common_close),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .clickable { onDismiss() }
                .padding(horizontal = 6.dp, vertical = 4.dp)
        )
    }
}

/**
 * 宽屏下的侧边导航栏。
 *
 * 未直接使用 Material3 的 NavigationRail：它默认宽度仅 80dp，空间不足时会自动隐藏 label，
 * 导致横屏时只剩图标。这里自实现一个 108dp 宽的侧边栏，图标与文字水平排列，文字始终可见。
 */
@Composable
private fun SideNavBar(
    current: Tab,
    onSelect: (Tab) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(net.laohuangmc.aiapi.ui.theme.AdaptiveSpec.SideNavWidth)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 8.dp)
    ) {
        Spacer(Modifier.height(14.dp))

        // 品牌标识
        Column(Modifier.padding(start = 8.dp)) {
            Text(
                text = "AI",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.nav_workbench),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(18.dp))

        // 导航项
        Tab.entries.forEach { item ->
            SideNavItem(
                item = item,
                selected = current == item,
                onClick = { onSelect(item) }
            )
            Spacer(Modifier.height(4.dp))
        }

        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SideNavItem(
    item: Tab,
    selected: Boolean,
    onClick: () -> Unit
) {
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                } else {
                    Color.Transparent
                }
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = stringResource(item.labelRes),
            tint = contentColor,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = stringResource(item.labelRes),
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}
