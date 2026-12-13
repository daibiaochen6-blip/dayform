package com.github.daibiaochen6blip.dayform.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.github.daibiaochen6blip.dayform.core.api.appearance.AppearanceConfig
import com.github.daibiaochen6blip.dayform.core.api.appearance.ColorSource
import com.github.daibiaochen6blip.dayform.core.api.appearance.SurfaceStyle
import com.github.daibiaochen6blip.dayform.core.api.appearance.ThemeMode
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.ThemeController
import ui.feice.mochi.theme.mochiGlassMaterials

/** 全局外观设置，页面与组件从这里读，不各自判断外观。 */
val LocalAppearance = staticCompositionLocalOf { AppearanceConfig() }

/** 当前组件风格，卡片等"正文容器"据此换质感。 */
val LocalSurfaceStyle = staticCompositionLocalOf { SurfaceStyle.MOCHI }

/**
 * 外观 -> 麻薯主题模式的映射。
 * 取色来源决定是否走 Monet（系统壁纸取色，Android 12+），明暗模式决定深浅。
 */
private fun AppearanceConfig.mochiMode(): ColorSchemeMode {
    val monet = colorSource == ColorSource.WALLPAPER
    return when (themeMode) {
        ThemeMode.SYSTEM -> if (monet) ColorSchemeMode.MonetSystem else ColorSchemeMode.System
        ThemeMode.LIGHT -> if (monet) ColorSchemeMode.MonetLight else ColorSchemeMode.Light
        ThemeMode.DARK -> if (monet) ColorSchemeMode.MonetDark else ColorSchemeMode.Dark
    }
}

private fun AppearanceConfig.keyColor(): Color = when (colorSource) {
    ColorSource.CUSTOM -> Color(seedColor)
    else -> Color(AppearanceConfig.DEFAULT_SEED)
}

/**
 * 全应用唯一的主题入口。
 *
 * 三个开关都在这里一次生效：
 * - 明暗：[AppearanceConfig.themeMode]
 * - 取色：[AppearanceConfig.colorSource]（壁纸取色 / 自定义 / 默认主题色）
 * - 组件风格：[AppearanceConfig.surfaceStyle]（麻薯纯色 / 液态玻璃材质）
 *
 * 页面不写外观分支，颜色与材质都从 [MochiTheme] 读。
 */
@Composable
fun DayformTheme(
    appearance: AppearanceConfig,
    content: @Composable () -> Unit,
) {
    val controller = remember { ThemeController() }

    // 属性是可观察状态，改了界面自动重组；这里只做同步，不重建控制器。
    SideEffect {
        val mode = appearance.mochiMode()
        if (controller.colorSchemeMode != mode) controller.colorSchemeMode = mode
        val seed = appearance.keyColor()
        if (controller.keyColor != seed) controller.keyColor = seed
    }

    val materials: MochiMaterials = remember(appearance.surfaceStyle) {
        if (appearance.surfaceStyle == SurfaceStyle.LIQUID_GLASS) {
            // 栏、面板、菜单、弹窗全部换成液态玻璃
            mochiGlassMaterials()
        } else {
            // 纯色麻薯风格：不启用任何玻璃材质
            MochiMaterials()
        }
    }

    CompositionLocalProvider(
        LocalAppearance provides appearance,
        LocalSurfaceStyle provides appearance.surfaceStyle,
    ) {
        // MochiTheme 自己会按配色同步状态栏 / 导航栏图标明暗（systemBarAppearance 默认开），
        // 这里不要重复设置，否则会和它的过渡动画抢同一个窗口控制器。
        MochiTheme(
            controller = controller,
            materials = materials,
            content = content,
        )
    }
}
