package cn.prologuez.simpleaccounting.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity

private val LightColorScheme = lightColorScheme()
private val DarkColorScheme = darkColorScheme()

/**
 * 主题入口。v1 先跟随系统深浅色；T7 会接入用户选择（深色 / 浅色 / 随系统）。
 */
@Composable
fun SimpleAccountingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val appColors = if (darkTheme) DarkAppColors else LightAppColors
    val appSpacing = AppSpacing(scale = spacingScaleForFontScale(LocalDensity.current.fontScale))

    CompositionLocalProvider(
        LocalAppColors provides appColors,
        LocalAppSpacing provides appSpacing,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content,
        )
    }
}
