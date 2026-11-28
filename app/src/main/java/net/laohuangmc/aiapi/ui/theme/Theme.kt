package net.laohuangmc.aiapi.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = AccentCyan,
    onPrimary = Color(0xFF00161E),
    primaryContainer = AccentCyanSoft,
    onPrimaryContainer = AccentCyan,
    secondary = AccentPurple,
    onSecondary = Color(0xFF130A30),
    secondaryContainer = Color(0xFF23203A),
    onSecondaryContainer = Color(0xFFCFC2FF),
    tertiary = AccentAmber,
    onTertiary = Color(0xFF231800),
    tertiaryContainer = Color(0xFF3A2C0C),
    onTertiaryContainer = AccentAmber,
    background = Graphite900,
    onBackground = TextPrimary,
    surface = Graphite850,
    onSurface = TextPrimary,
    surfaceVariant = Graphite800,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = Graphite800,
    surfaceContainerHigh = Graphite750,
    surfaceContainerHighest = Graphite700,
    surfaceContainerLow = Graphite850,
    surfaceContainerLowest = Graphite900,
    outline = BorderStrong,
    outlineVariant = BorderSubtle,
    error = AccentRed,
    onError = Color(0xFF2B0000),
    errorContainer = Color(0xFF3B1414),
    onErrorContainer = Color(0xFFFFB4B4),
    inverseSurface = TextPrimary,
    inverseOnSurface = Graphite900
)

private val LightColors = lightColorScheme(
    primary = LightAccent,
    onPrimary = Color.White,
    primaryContainer = LightAccentSoft,
    onPrimaryContainer = Color(0xFF00232C),
    secondary = Color(0xFF6B4FBD),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAE3FA),
    onSecondaryContainer = Color(0xFF21134A),
    tertiary = Color(0xFF9A6A00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFF0CE),
    onTertiaryContainer = Color(0xFF2E1F00),
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceAlt,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceAlt,
    surfaceContainerHighest = LightSurfaceAlt,
    surfaceContainerLow = LightSurface,
    surfaceContainerLowest = Color.White,
    outline = LightBorder,
    outlineVariant = Color(0xFFE8EDF3),
    error = Color(0xFFC23B3B),
    onError = Color.White
)

/**
 * 应用主题。
 *
 * 性能说明：在低端设备上（如 MT6765），Compose 的语义树构建（为 TalkBack 服务）
 * 会在每次布局后遍历整棵节点树，实测占用主线程约 2 秒。
 * 本项目通过 `MainActivity` 中的 `clearAndSetSemantics` 策略关闭了非必要的语义合并，
 * 以此换取显著的启动与滚动性能提升。
 */
@Composable
fun AiApiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
