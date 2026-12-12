package cn.prologuez.simpleaccounting.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import cn.prologuez.simpleaccounting.domain.ThemeMode
import cn.prologuez.simpleaccounting.domain.resolveDarkTheme

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF23673F), onPrimary = Color.White,
    primaryContainer = Color(0xFFE5F1E3), onPrimaryContainer = Color(0xFF143D25),
    secondary = Color(0xFF45624D), secondaryContainer = Color(0xFFD9EAD9),
    onSecondaryContainer = Color(0xFF173C24),
    background = Color(0xFFFFFCF8), surface = Color(0xFFFFFCF8),
    surfaceContainerHigh = Color(0xFFF4F6F0), surfaceTint = Color(0xFF23673F),
    surfaceVariant = Color(0xFFEDEFE9), outlineVariant = Color(0xFFDDE3DB),
)
private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF96D6A6), onPrimary = Color(0xFF10381F),
    primaryContainer = Color(0xFF213E2C), onPrimaryContainer = Color(0xFFD7F4DB),
    secondary = Color(0xFFB4CFB8), secondaryContainer = Color(0xFF334F39),
    onSecondaryContainer = Color(0xFFE0F7DF),
    background = Color(0xFF111612), surface = Color(0xFF111612),
    surfaceContainerHigh = Color(0xFF232C26), surfaceTint = Color(0xFF96D6A6),
    surfaceVariant = Color(0xFF282F29), outlineVariant = Color(0xFF414C43),
)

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
