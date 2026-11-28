package net.laohuangmc.aiapi.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * 项目内自建的图标集。
 *
 * 为什么不直接用 `androidx.compose.material:material-icons-extended`：
 * 该库包含约 1 万个图标（单个 class 一个 ImageVector），会显著增大 DEX 体积，
 * 在 MT6765 这类低端设备上拖慢冷启动的类加载与 dex 校验。
 *
 * 这里仅保留项目实际用到的图标，每个都是单个 ImageVector，构建期即可裁剪。
 * 图形数据取自 Material Symbols（Apache-2.0）。
 */
object AppIcons {

    // ---------------------------------------------------------------- 导航

    val ChatBubbleOutline: ImageVector by lazy {
        icon(
            "ChatBubbleOutline",
            "M20 2H4c-1.1 0-2 .9-2 2v18l4-4h14c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2z" +
                "m0 14H5.17L4 17.17V4h16v12z"
        )
    }

    val BarChart: ImageVector by lazy {
        icon(
            "BarChart",
            "M5 9.2h3V19H5zM10.6 5h2.8v14h-2.8zm5.6 8H19v6h-2.8z"
        )
    }

    val Tune: ImageVector by lazy {
        icon(
            "Tune",
            "M3 17v2h6v-2H3zM3 5v2h10V5H3zm10 16v-2h8v-2h-8v-2h-2v6h2zM7 9v2H3v2h4v2h2V9H7z" +
                "m14 4v-2H11v2h10zm-6-4h2V7h4V5h-4V3h-2v6z"
        )
    }

    // ---------------------------------------------------------------- 通用操作

    val Add: ImageVector by lazy {
        icon("Add", "M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z")
    }

    val Delete: ImageVector by lazy {
        icon(
            "Delete",
            "M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z"
        )
    }

    val Edit: ImageVector by lazy {
        icon(
            "Edit",
            "M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25zM20.71 7.04c.39-.39.39-1.02 0-1.41" +
                "l-2.34-2.34c-.39-.39-1.02-.39-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z"
        )
    }

    val Check: ImageVector by lazy {
        icon("Check", "M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z")
    }

    val ContentCopy: ImageVector by lazy {
        icon(
            "ContentCopy",
            "M16 1H4c-1.1 0-2 .9-2 2v14h2V3h12V1zm3 4H8c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h11" +
                "c1.1 0 2-.9 2-2V7c0-1.1-.9-2-2-2zm0 16H8V7h11v14z"
        )
    }

    val IosShare: ImageVector by lazy {
        icon(
            "IosShare",
            "M16 5l-1.42 1.42-1.59-1.59V16h-1.98V4.83L9.42 6.42 8 5l4-4 4 4zm4 5v11c0 1.1-.9 2-2 2" +
                "H6c-1.11 0-2-.9-2-2V10c0-1.11.89-2 2-2h3v2H6v11h12V10h-3V8h3c1.1 0 2 .89 2 2z"
        )
    }

    val Menu: ImageVector by lazy {
        icon("Menu", "M3 18h18v-2H3v2zm0-5h18v-2H3v2zm0-7v2h18V6H3z")
    }

    val MoreVert: ImageVector by lazy {
        icon(
            "MoreVert",
            "M12 8c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zm0 2c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2" +
                "-.9-2-2-2zm0 6c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z"
        )
    }

    val PushPin: ImageVector by lazy {
        icon(
            "PushPin",
            "M16 9V4h1c.55 0 1-.45 1-1s-.45-1-1-1H7c-.55 0-1 .45-1 1s.45 1 1 1h1v5c0 1.66-1.34 3-3 3" +
                "v2h5.97v7l1 1 1-1v-7H19v-2c-1.66 0-3-1.34-3-3z"
        )
    }

    val Refresh: ImageVector by lazy {
        icon(
            "Refresh",
            "M17.65 6.35C16.2 4.9 14.21 4 12 4c-4.42 0-7.99 3.58-8 8s3.58 8 8 8c3.73 0 6.84-2.55 " +
                "7.73-6h-2.08c-.82 2.33-3.04 4-5.65 4-3.31 0-6-2.69-6-6s2.69-6 6-6c1.66 0 3.14.69 " +
                "4.22 1.78L13 11h7V4l-2.35 2.35z"
        )
    }

    val Stop: ImageVector by lazy {
        icon("Stop", "M6 6h12v12H6z")
    }

    val ArrowUpward: ImageVector by lazy {
        icon("ArrowUpward", "M4 12l1.41 1.41L11 7.83V20h2V7.83l5.58 5.59L20 12l-8-8-8 8z")
    }

    val ExpandLess: ImageVector by lazy {
        icon("ExpandLess", "M12 8l-6 6 1.41 1.41L12 10.83l4.59 4.58L18 14z")
    }

    val ExpandMore: ImageVector by lazy {
        icon("ExpandMore", "M16.59 8.59L12 13.17 7.41 8.59 6 10l6 6 6-6z")
    }

    // ---------------------------------------------------------------- 语义图标

    val Settings: ImageVector by lazy {
        icon(
            "Settings",
            "M19.14 12.94c.04-.3.06-.61.06-.94 0-.32-.02-.64-.07-.94l2.03-1.58c.18-.14.23-.41.12-.61" +
                "l-1.92-3.32c-.12-.22-.37-.29-.59-.22l-2.39.96c-.5-.38-1.03-.7-1.62-.94l-.36-2.54" +
                "c-.04-.24-.24-.41-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94" +
                "l-2.39-.96c-.22-.08-.47 0-.59.22L2.74 8.87c-.12.21-.08.47.12.61l2.03 1.58c-.05.3-.09.63" +
                "-.09.94s.02.64.07.94l-2.03 1.58c-.18.14-.23.41-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39" +
                "-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54" +
                "c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32c.12-.22.07-.47-.12-.61" +
                "l-2.01-1.58zM12 15.6c-1.98 0-3.6-1.62-3.6-3.6s1.62-3.6 3.6-3.6 3.6 1.62 3.6 3.6-1.62 " +
                "3.6-3.6 3.6z"
        )
    }

    val AutoAwesome: ImageVector by lazy {
        icon(
            "AutoAwesome",
            "M19 9l1.25-2.75L23 5l-2.75-1.25L19 1l-1.25 2.75L15 5l2.75 1.25L19 9zm-7.5.5L9 4 6.5 9.5 " +
                "1 12l5.5 2.5L9 20l2.5-5.5L17 12l-5.5-2.5zM19 15l-1.25 2.75L15 19l2.75 1.25L19 23l1.25" +
                "-2.75L23 19l-2.75-1.25L19 15z"
        )
    }

    val Construction: ImageVector by lazy {
        icon(
            "Construction",
            "M13.7 18.29l-2.83-2.83c-.39-.39-1.02-.39-1.41 0l-5.66 5.66c-.39.39-.39 1.02 0 1.41" +
                ".39.39 1.02.39 1.41 0l5.66-5.66c.39-.39.39-1.02 0-1.41l-.17.17zM22.6 6.29l-4.24-4.24" +
                "c-.39-.39-1.02-.39-1.41 0-.39.39-.39 1.02 0 1.41L17.17 4 13 8.17l-1.41-1.41-1.41 1.41" +
                " 1.41 1.41-3.54 3.54-4.24-4.24-1.41 1.41 4.24 4.24-3.54 3.54-1.41-1.41-1.41 1.41 1.41 " +
                "1.41 1.41 1.41 1.41-1.41-1.41-1.41 3.54-3.54 4.24 4.24 1.41-1.41-4.24-4.24 3.54-3.54 " +
                "1.41 1.41 1.41-1.41-1.41-1.41 6.37-6.37c.39-.39.39-1.02 0-1.41z"
        )
    }

    val Psychology: ImageVector by lazy {
        icon(
            "Psychology",
            "M13 8.57c-.79 0-1.43.64-1.43 1.43s.64 1.43 1.43 1.43 1.43-.64 1.43-1.43S13.79 8.57 13 " +
                "8.57z M13 3C9.25 3 6.2 5.94 6.02 9.64 3.87 10.16 2 11.95 2 14.5c0 2.89 2.36 5.21 5.26 " +
                "5.21H13v2.29c0 .39.32.71.71.71h.58c.39 0 .71-.32.71-.71V20.02h3c.55 0 1-.45 1-1V17h1" +
                "c.55 0 1-.45 1-1v-2.5c0-.55-.45-1-1-1h-1C19.84 7.29 16.79 3 13 3zM13 17h-2.5c-.83 0-1.5" +
                "-.67-1.5-1.5S9.67 14 10.5 14H13v3z M13 12.5h-2V11h2v1.5z"
        )
    }

    val Assessment: ImageVector by lazy {
        icon(
            "Assessment",
            "M19 3H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zM9 17H7v-7h2" +
                "v7zm4 0h-2V7h2v10zm4 0h-2v-4h2v4z"
        )
    }

    val Description: ImageVector by lazy {
        icon(
            "Description",
            "M14 2H6c-1.1 0-1.99.9-1.99 2L4 20c0 1.1.89 2 1.99 2H18c1.1 0 2-.9 2-2V8l-6-6zm2 16H8v-2" +
                "h8v2zm0-4H8v-2h8v2zm-3-5V3.5L18.5 9H13z"
        )
    }

    val Key: ImageVector by lazy {
        icon(
            "Key",
            "M21 10h-8.35C11.83 7.67 9.61 6 7 6c-3.31 0-6 2.69-6 6s2.69 6 6 6c2.61 0 4.83-1.67 5.65-4" +
                "H13l2 2 2-2 2 2 4-4-2-2zM7 15c-1.65 0-3-1.35-3-3s1.35-3 3-3 3 1.35 3 3-1.35 3-3 3z"
        )
    }

    val SmartToy: ImageVector by lazy {
        icon(
            "SmartToy",
            "M20 9V7c0-1.1-.9-2-2-2h-3c0-1.66-1.34-3-3-3S9 3.34 9 5H6c-1.1 0-2 .9-2 2v2c-1.66 0-3 1.34" +
                "-3 3s1.34 3 3 3v4c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2v-4c1.66 0 3-1.34 3-3s-1.34-3-3-3zM7.5 " +
                "11.5C7.5 10.67 8.17 10 9 10s1.5.67 1.5 1.5S9.83 13 9 13s-1.5-.67-1.5-1.5zM16 17H8v-2h8v2z" +
                "m-1-4c-.83 0-1.5-.67-1.5-1.5S14.17 10 15 10s1.5.67 1.5 1.5S15.83 13 15 13z"
        )
    }

    val Chat: ImageVector by lazy {
        icon(
            "Chat",
            "M20 2H4c-1.1 0-1.99.9-1.99 2L2 22l4-4h14c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zM6 9h12v2H6V9zm8 " +
                "5H6v-2h8v2zm4-6H6V6h12v2z"
        )
    }

    // ---------------------------------------------------------------- 构建辅助

    /**
     * 用 24dp 视口与单条 path 创建 ImageVector。
     * 相比 material-icons 的写法省去大量重复代码，且对象数量不变。
     */
    private fun icon(name: String, pathData: String): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            addPath(
                pathData = addPathNodes(pathData),
                fill = SolidColor(Color.Black)
            )
        }.build()
}
