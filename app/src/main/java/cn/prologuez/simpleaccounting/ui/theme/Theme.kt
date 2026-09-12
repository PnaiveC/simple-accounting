package cn.prologuez.simpleaccounting.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import cn.prologuez.simpleaccounting.domain.ThemeMode
import cn.prologuez.simpleaccounting.domain.resolveDarkTheme

private val LightColorScheme = lightColorScheme()
private val DarkColorScheme = darkColorScheme()

/**
 * 主题入口。默认随系统，用户在设置面板里选择浅色/深色后由 MainActivity 传入。
 */
@Composable
fun SimpleAccountingTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = resolveDarkTheme(themeMode, isSystemInDarkTheme())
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
