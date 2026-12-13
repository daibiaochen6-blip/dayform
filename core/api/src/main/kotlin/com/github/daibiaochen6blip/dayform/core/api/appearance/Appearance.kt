package com.github.daibiaochen6blip.dayform.core.api.appearance

/** 明暗模式：跟随系统 / 强制浅色 / 强制深色。 */
enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色"),
}

/** 主色来源：主题内置种子色 / 跟随壁纸取色（系统 Monet）/ 自定义颜色。 */
enum class ColorSource(val label: String) {
    THEME("默认主题色"),
    WALLPAPER("跟随壁纸"),
    CUSTOM("自定义颜色"),
}

/**
 * 组件视觉风格。
 * - [MOCHI]：麻薯纯色风格（实心卡片、投影）
 * - [LIQUID_GLASS]：同一组件库的液态玻璃材质（AGSL 折射，Android 13+ 完整效果）
 *
 * 切换在主题根部一次性生效，页面内不写任何外观分支。
 */
enum class SurfaceStyle(val label: String) {
    MOCHI("麻薯风格"),
    LIQUID_GLASS("液态玻璃"),
}

/** 底栏标签显示方式。 */
enum class TabLabelMode(val label: String) {
    ICON_ONLY("仅图标"),
    ICON_AND_LABEL("图标与文字"),
}

/**
 * 全局外观设置。core:api 是纯 JVM 模块，这里只放数据，不放 Compose 类型。
 * [seedColor] 为 ARGB 整数，仅在 [colorSource] == CUSTOM 时生效。
 */
data class AppearanceConfig(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorSource: ColorSource = ColorSource.WALLPAPER,
    val seedColor: Long = DEFAULT_SEED,
    val surfaceStyle: SurfaceStyle = SurfaceStyle.MOCHI,
    val tabLabelMode: TabLabelMode = TabLabelMode.ICON_AND_LABEL,
    val tabAutoHide: Boolean = true,
) {
    companion object {
        const val DEFAULT_SEED: Long = 0xFF2E6B5E
    }
}
