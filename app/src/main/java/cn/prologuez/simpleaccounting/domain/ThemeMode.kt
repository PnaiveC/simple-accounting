package cn.prologuez.simpleaccounting.domain

/** 设置里的主题三态；默认随系统（plan.md 的 F5）。 */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    ;

    companion object {
        /** 兼容旧版本或损坏数据：认不出的值一律回到默认「随系统」。 */
        fun fromStored(value: String?): ThemeMode =
            entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}

/** 把用户选择解析成实际深浅色；纯函数，便于 JVM 单测覆盖三态。 */
fun resolveDarkTheme(themeMode: ThemeMode, systemInDarkTheme: Boolean): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> systemInDarkTheme
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}
