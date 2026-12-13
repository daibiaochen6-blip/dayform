package com.github.daibiaochen6blip.dayform.core.kernel

import android.content.Context
import android.util.Log
import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaService
import com.github.daibiaochen6blip.dayform.core.api.event.KernelReadyEvent
import com.github.daibiaochen6blip.dayform.core.api.event.PluginDisabledEvent
import com.github.daibiaochen6blip.dayform.core.api.event.PluginEnabledEvent
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginId
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginState
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginSupplier
import com.github.daibiaochen6blip.dayform.core.api.settings.SettingSpec
import com.github.daibiaochen6blip.dayform.core.eventbus.TypedEventBus
import com.github.daibiaochen6blip.dayform.core.registry.PluginRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 生命周期编排：注册 -> 初始化 -> 注册导航/设置 -> 启用；停用时只撤销注册并关闭句柄，不删数据。
 */
class PluginManager(
    private val context: Context,
    private val registry: PluginRegistry,
    private val navigation: NavigationManager,
    private val settings: SettingsManager,
    private val database: DatabaseEngine,
    private val bus: TypedEventBus,
    private val tracker: SubscriptionTracker,
    private val uiHolder: UiStateHolder,
    private val agenda: AgendaService,
) {

    private val kernelId = PluginId(KERNEL_NAMESPACE)
    private val contexts = mutableMapOf<String, PluginContextImpl>()
    private val declaredSettings = mutableMapOf<String, MutableList<SettingSpec>>()

    private val _infos = MutableStateFlow<List<PluginInfo>>(emptyList())
    val infos: StateFlow<List<PluginInfo>> = _infos.asStateFlow()

    /** 最近一次 boot 传入的清单，供重试使用 */
    private var lastSuppliers: List<PluginSupplier> = emptyList()

    fun boot(suppliers: List<PluginSupplier>) {
        lastSuppliers = suppliers
        suppliers.forEach { supplier ->
            if (!registry.register(supplier)) {
                Log.w(TAG, "插件注册失败: ${supplier.pluginId}")
            }
        }
        registry.validate().forEach { problem -> Log.w(TAG, "注册中心问题: $problem") }

        registry.startupOrder().forEach { id ->
            val wanted = settings.getBoolean(KERNEL_NAMESPACE, enabledKey(id), true)
            if (wanted) {
                enable(id)
            } else {
                runCatching { registry.transition(id, PluginState.DISABLED) }
            }
        }
        publishInfos()
        bus.publish(
            KernelReadyEvent(
                pluginCount = registry.all().count { it.state == PluginState.ENABLED },
                sourcePluginId = kernelId,
            ),
        )
    }

    fun enable(id: PluginId) {
        val record = registry.get(id) ?: return
        if (record.state == PluginState.ENABLED) return
        val plugin = record.plugin
        try {
            val pluginContext = contexts.getOrPut(id.value) { createContext(id) }

            // 首次激活才执行 registerDatabase / registerEvents / initialize
            if (record.state == PluginState.REGISTERED) {
                plugin.registerDatabase(DatabaseRegistrarImpl(database))
                plugin.registerEvents(EventRegistrarImpl(id, bus, tracker))
                plugin.initialize(pluginContext)
                registry.transition(id, PluginState.INITIALIZED)
            }

            declaredSettings.remove(id.value)
            plugin.registerNavigation(NavigationRegistrarImpl(id, navigation))
            plugin.registerSettings(SettingsRegistrarImpl(id, declaredSettings))
            registry.transition(id, PluginState.ENABLED)
            plugin.onEnable(pluginContext)

            settings.putBoolean(KERNEL_NAMESPACE, enabledKey(id), true)
            publishInfos()
            bus.publish(PluginEnabledEvent(target = id, sourcePluginId = kernelId))
        } catch (throwable: Throwable) {
            Log.e(TAG, "启用插件失败: $id", throwable)
            runCatching { registry.transition(id, PluginState.ERROR) }
            publishInfos()
        }
    }

    fun disable(id: PluginId) {
        val record = registry.get(id) ?: return
        if (record.state != PluginState.ENABLED) return
        val plugin = record.plugin

        val pluginContext = contexts[id.value]
        if (pluginContext != null) {
            runCatching { plugin.onDisable(pluginContext) }
        }

        // 撤销注册：导航入口消失、设置项移除、事件订阅取消、数据库句柄关闭（文件保留）
        navigation.unregisterAll(id)
        declaredSettings.remove(id.value)
        tracker.cancelAll(id)
        database.close(id.value)
        registry.transition(id, PluginState.DISABLED)

        settings.putBoolean(KERNEL_NAMESPACE, enabledKey(id), false)
        publishInfos()
        bus.publish(PluginDisabledEvent(target = id, sourcePluginId = kernelId))
    }

    fun isEnabled(id: PluginId): Boolean = registry.get(id)?.state == PluginState.ENABLED

    /**
     * 重试加载失败的插件：已经在跑的插件不动，也不碰任何数据。
     * 如果一个都没注册上（启动阶段就失败），用记下的清单重新启动一次。
     */
    fun retryFailed() {
        val all = registry.all()
        if (all.isEmpty()) {
            if (lastSuppliers.isNotEmpty()) boot(lastSuppliers)
            return
        }
        all.filter { it.state == PluginState.ERROR }.forEach { enable(it.plugin.pluginId) }
        publishInfos()
    }

    private fun createContext(id: PluginId) = PluginContextImpl(
        pluginId = id,
        navigation = NavigationServiceImpl(navigation),
        events = NamespacedEventBus(id, bus, tracker),
        database = NamespacedDatabase(id, database),
        permissions = PermissionManager(context),
        settings = NamespacedSettings(id, settings),
        ui = UiService(uiHolder, bus),
        agenda = agenda,
        logger = AndroidLogger(id),
    )

    private fun publishInfos() {
        _infos.value = registry.all().map { record ->
            val plugin = record.plugin
            PluginInfo(
                id = plugin.pluginId,
                name = plugin.pluginName,
                description = plugin.pluginDescription,
                version = plugin.pluginVersion.toString(),
                state = record.state,
                settings = declaredSettings[plugin.pluginId.value]?.toList() ?: emptyList(),
            )
        }
    }

    private fun enabledKey(id: PluginId) = "enabled.${id.value}"

    private companion object {
        const val TAG = "DayformKernel"
    }
}
