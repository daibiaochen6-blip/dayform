package com.github.daibiaochen6blip.dayform.core.api.plugin

/**
 * 由 KSP 在编译期为每个 @Plugin 类生成实现，内核只依赖该接口。
 */
interface PluginSupplier {
    val pluginId: PluginId
    val declaredVersion: String
    fun create(): Plugin
}
