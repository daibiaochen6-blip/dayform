package com.github.daibiaochen6blip.dayform.core.api.plugin

/**
 * 插件登记项。每个插件模块提供一个实现，由 app 的 PluginCatalog 显式列出；
 * 内核只依赖该接口，不认识任何具体插件。
 */
interface PluginSupplier {
    val pluginId: PluginId
    val declaredVersion: String
    fun create(): Plugin
}
