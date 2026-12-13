package com.github.daibiaochen6blip.dayform.core.kernel

import android.content.Context
import com.github.daibiaochen6blip.dayform.core.api.appearance.ColorSource
import com.github.daibiaochen6blip.dayform.core.api.appearance.SurfaceStyle
import com.github.daibiaochen6blip.dayform.core.api.appearance.TabLabelMode
import com.github.daibiaochen6blip.dayform.core.api.appearance.ThemeMode
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginId
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginSupplier
import com.github.daibiaochen6blip.dayform.core.eventbus.TypedEventBus
import com.github.daibiaochen6blip.dayform.core.registry.PluginRegistry
import kotlinx.coroutines.flow.StateFlow

/**
 * 内核门面。app 壳只创建它、交给 UI，不持有任何业务逻辑。
 */
class DayformEngine(context: Context) {

    private val appContext = context.applicationContext
    private val bus = TypedEventBus()
    private val registry = PluginRegistry()
    private val tracker = SubscriptionTracker()

    private val settings = SettingsManager(appContext)
    private val database = DatabaseEngine(appContext)

    val navigation = NavigationManager()
    val uiState = UiStateHolder(appContext, settings)

    /** 全局外观（明暗 / 取色 / 组件风格 / 底栏形态）。 */
    val appearance = AppearanceState(settings)

    /** 跨插件只读的日期视图。 */
    val agenda = AgendaServiceImpl()

    private val manager = PluginManager(
        context = appContext,
        registry = registry,
        navigation = navigation,
        settings = settings,
        database = database,
        bus = bus,
        tracker = tracker,
        uiHolder = uiState,
        agenda = agenda,
    )

    val pluginInfos: StateFlow<List<PluginInfo>> = manager.infos

    fun boot(suppliers: List<PluginSupplier>) {
        manager.boot(suppliers)
    }

    /**
     * 重试加载失败的插件。用户在"主页面没有加载完整"的界面上点重新加载时走这里：
     * 已经正常工作的插件不会被重启，也不会碰任何数据。
     */
    fun retryBoot() = manager.retryFailed()

    fun enable(id: PluginId) = manager.enable(id)

    fun disable(id: PluginId) = manager.disable(id)

    fun isEnabled(id: PluginId): Boolean = manager.isEnabled(id)

    /* ---------------- 外观 ---------------- */

    fun setThemeMode(mode: ThemeMode) = appearance.update { it.copy(themeMode = mode) }

    fun setColorSource(source: ColorSource) = appearance.update { it.copy(colorSource = source) }

    fun setSeedColor(argb: Long) = appearance.update {
        it.copy(seedColor = argb, colorSource = ColorSource.CUSTOM)
    }

    fun setSurfaceStyle(style: SurfaceStyle) = appearance.update { it.copy(surfaceStyle = style) }

    fun setTabLabelMode(mode: TabLabelMode) = appearance.update { it.copy(tabLabelMode = mode) }

    fun setTabAutoHide(autoHide: Boolean) = appearance.update { it.copy(tabAutoHide = autoHide) }

    fun getBooleanSetting(pluginId: PluginId, key: String, default: Boolean): Boolean =
        settings.getBoolean(pluginId.value, key, default)

    fun putBooleanSetting(pluginId: PluginId, key: String, value: Boolean) =
        settings.putBoolean(pluginId.value, key, value)

    fun getStringSetting(pluginId: PluginId, key: String, default: String): String =
        settings.getString(pluginId.value, key, default)

    fun putStringSetting(pluginId: PluginId, key: String, value: String) =
        settings.putString(pluginId.value, key, value)
}
