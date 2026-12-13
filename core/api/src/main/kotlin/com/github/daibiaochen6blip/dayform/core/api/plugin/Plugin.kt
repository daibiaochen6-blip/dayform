package com.github.daibiaochen6blip.dayform.core.api.plugin

import com.github.daibiaochen6blip.dayform.core.api.context.PluginContext
import com.github.daibiaochen6blip.dayform.core.api.database.DatabaseRegistrar
import com.github.daibiaochen6blip.dayform.core.api.event.EventRegistrar
import com.github.daibiaochen6blip.dayform.core.api.nav.NavigationRegistrar
import com.github.daibiaochen6blip.dayform.core.api.settings.SettingsRegistrar

/**
 * 插件契约。内核只依赖这个接口，不认识任何具体插件。
 */
interface Plugin {
    val pluginId: PluginId
    val pluginName: String
    val pluginVersion: Version
    val pluginDescription: String
    val pluginDependencies: List<PluginId>

    val conflictingPlugins: List<PluginId> get() = emptyList()
    val minKernelVersion: Version get() = Version.KERNEL
    val priority: PluginPriority get() = PluginPriority.NORMAL

    fun initialize(context: PluginContext)
    fun onEnable(context: PluginContext)
    fun onDisable(context: PluginContext)

    fun registerNavigation(registrar: NavigationRegistrar)
    fun registerSettings(registrar: SettingsRegistrar)
    fun registerDatabase(registrar: DatabaseRegistrar)
    fun registerEvents(registrar: EventRegistrar)

    fun dispose()
}

/**
 * 所有方法都有空实现，插件只覆写需要的部分。
 */
abstract class AbstractPlugin : Plugin {

    override val pluginDependencies: List<PluginId> get() = emptyList()

    override fun initialize(context: PluginContext) = Unit
    override fun onEnable(context: PluginContext) = Unit
    override fun onDisable(context: PluginContext) = Unit

    override fun registerNavigation(registrar: NavigationRegistrar) = Unit
    override fun registerSettings(registrar: SettingsRegistrar) = Unit
    override fun registerDatabase(registrar: DatabaseRegistrar) = Unit
    override fun registerEvents(registrar: EventRegistrar) = Unit

    override fun dispose() = Unit
}
