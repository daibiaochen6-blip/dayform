package com.github.daibiaochen6blip.dayform.core.kernel

import android.content.Context
import com.github.daibiaochen6blip.dayform.core.api.event.ThemeChangedEvent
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

    private val manager = PluginManager(
        context = appContext,
        registry = registry,
        navigation = navigation,
        settings = settings,
        database = database,
        bus = bus,
        tracker = tracker,
        uiHolder = uiState,
    )

    val pluginInfos: StateFlow<List<PluginInfo>> = manager.infos

    fun boot(suppliers: List<PluginSupplier>) {
        manager.boot(suppliers)
    }

    fun enable(id: PluginId) = manager.enable(id)

    fun disable(id: PluginId) = manager.disable(id)

    fun isEnabled(id: PluginId): Boolean = manager.isEnabled(id)

    fun setDarkTheme(dark: Boolean) {
        uiState.setDark(dark)
        bus.publish(ThemeChangedEvent(dark = dark, sourcePluginId = PluginId(KERNEL_NAMESPACE)))
    }

    fun getBooleanSetting(pluginId: PluginId, key: String, default: Boolean): Boolean =
        settings.getBoolean(pluginId.value, key, default)

    fun putBooleanSetting(pluginId: PluginId, key: String, value: Boolean) =
        settings.putBoolean(pluginId.value, key, value)
}
