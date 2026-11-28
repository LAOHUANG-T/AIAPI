package net.laohuangmc.aiapi.ui.theme

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 侧边导航的宽度。
 * Material3 的 NavigationRail 默认 80dp，空间不足会自动隐藏 label，因此这里自实现宽栏。
 */
object AdaptiveSpec {
    /** 启用侧边导航的宽度阈值（dp）。 */
    val WideThreshold: Dp = 600.dp

    /** 横屏判定的最小高度（dp）。 */
    val MinLandscapeHeight: Dp = 400.dp

    /** 侧边导航栏宽度。 */
    val SideNavWidth: Dp = 108.dp
}

/**
 * 当前窗口的布局信息，供各屏幕按需调整。
 *
 * @param isWide 是否为宽屏（使用侧边导航 + 更宽的气泡）
 * @param isLandscape 是否为横屏（高度受限，需压缩垂直间距）
 * @param width 可用宽度
 * @param height 可用高度
 */
data class WindowLayout(
    val isWide: Boolean,
    val isLandscape: Boolean,
    val width: Dp,
    val height: Dp
) {
    /**
     * 消息气泡的最大宽度。
     * 窄屏贴近全宽以利用空间；宽屏限制为阅读友好宽度（过长行宽会降低可读性）。
     */
    val bubbleMaxWidth: Dp
        get() = if (isWide) {
            (width * 0.6f).coerceIn(280.dp, 680.dp)
        } else {
            (width * 0.82f).coerceIn(160.dp, 520.dp)
        }

    /** 内容区外边距，横屏时更紧凑。 */
    val contentPadding: Dp get() = if (isLandscape) 8.dp else 14.dp

    /** 会话列表抽屉宽度。 */
    val drawerWidth: Dp get() = if (isWide) 340.dp else 300.dp
}

private val LocalWindowLayout = compositionLocalOf {
    WindowLayout(isWide = false, isLandscape = false, width = 360.dp, height = 640.dp)
}

/**
 * 读取当前窗口布局（由 [ProvideWindowLayout] 提供）。
 */
@Composable
fun windowLayout(): WindowLayout = LocalWindowLayout.current

/**
 * 在顶部包裹一次，计算并向下提供窗口布局。
 * 基于 BoxWithConstraints，屏幕旋转或窗口缩放时自动重组更新。
 */
@Composable
fun ProvideWindowLayout(content: @Composable () -> Unit) {
    BoxWithConstraints {
        val layout = WindowLayout(
            isWide = maxWidth >= AdaptiveSpec.WideThreshold,
            isLandscape = maxWidth > maxHeight && maxHeight >= AdaptiveSpec.MinLandscapeHeight,
            width = maxWidth,
            height = maxHeight
        )
        CompositionLocalProvider(LocalWindowLayout provides layout) {
            content()
        }
    }
}
