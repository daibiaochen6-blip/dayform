package com.github.daibiaochen6blip.dayform.core.kernel

import com.github.daibiaochen6blip.dayform.core.api.appearance.AppearanceConfig
import com.github.daibiaochen6blip.dayform.core.api.appearance.ColorSource
import com.github.daibiaochen6blip.dayform.core.api.appearance.SurfaceStyle
import com.github.daibiaochen6blip.dayform.core.api.appearance.TabLabelMode
import com.github.daibiaochen6blip.dayform.core.api.appearance.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 外观状态的唯一持有者：内存里是可观察状态，落盘在 kernel 命名空间。
 * 页面只读 [config]，所有改动都走这里，因此切换立即全局生效。
 */
class AppearanceState(private val settings: SettingsManager) {

    private val _config = MutableStateFlow(load())
    val config: StateFlow<AppearanceConfig> = _config.asStateFlow()

    private fun load(): AppearanceConfig = AppearanceConfig(
        themeMode = settings.getString(KERNEL_NAMESPACE, KEY_THEME_MODE, ThemeMode.SYSTEM.name)
            .toEnum(ThemeMode.SYSTEM),
        colorSource = settings.getString(KERNEL_NAMESPACE, KEY_COLOR_SOURCE, ColorSource.WALLPAPER.name)
            .toEnum(ColorSource.WALLPAPER),
        seedColor = settings.getLong(
            KERNEL_NAMESPACE,
            KEY_SEED,
            AppearanceConfig.DEFAULT_SEED,
        ),
        surfaceStyle = settings.getString(
            KERNEL_NAMESPACE,
            KEY_SURFACE_STYLE,
            SurfaceStyle.MOCHI.name,
        ).toEnum(SurfaceStyle.MOCHI),
        tabLabelMode = settings.getString(
            KERNEL_NAMESPACE,
            KEY_TAB_LABELS,
            TabLabelMode.ICON_AND_LABEL.name,
        ).toEnum(TabLabelMode.ICON_AND_LABEL),
        tabAutoHide = settings.getBoolean(KERNEL_NAMESPACE, KEY_TAB_AUTO_HIDE, true),
    )

    fun update(transform: (AppearanceConfig) -> AppearanceConfig) {
        val next = transform(_config.value)
        if (next == _config.value) return
        _config.value = next
        settings.putString(KERNEL_NAMESPACE, KEY_THEME_MODE, next.themeMode.name)
        settings.putString(KERNEL_NAMESPACE, KEY_COLOR_SOURCE, next.colorSource.name)
        settings.putLong(KERNEL_NAMESPACE, KEY_SEED, next.seedColor)
        settings.putString(KERNEL_NAMESPACE, KEY_SURFACE_STYLE, next.surfaceStyle.name)
        settings.putString(KERNEL_NAMESPACE, KEY_TAB_LABELS, next.tabLabelMode.name)
        settings.putBoolean(KERNEL_NAMESPACE, KEY_TAB_AUTO_HIDE, next.tabAutoHide)
    }

    fun value(): AppearanceConfig = _config.value

    private inline fun <reified T : Enum<T>> String.toEnum(fallback: T): T =
        runCatching { enumValueOf<T>(this) }.getOrDefault(fallback)

    private companion object {
        const val KEY_THEME_MODE = "appearance.themeMode"
        const val KEY_COLOR_SOURCE = "appearance.colorSource"
        const val KEY_SEED = "appearance.seedColor"
        const val KEY_SURFACE_STYLE = "appearance.surfaceStyle"
        const val KEY_TAB_LABELS = "appearance.tabLabels"
        const val KEY_TAB_AUTO_HIDE = "appearance.tabAutoHide"
    }
}
