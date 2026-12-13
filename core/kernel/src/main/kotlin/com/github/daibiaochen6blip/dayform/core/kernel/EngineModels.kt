package com.github.daibiaochen6blip.dayform.core.kernel

import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginId
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginState
import com.github.daibiaochen6blip.dayform.core.api.service.Subscription
import com.github.daibiaochen6blip.dayform.core.api.settings.SettingSpec

/** 内核自身的设置命名空间。 */
const val KERNEL_NAMESPACE: String = "kernel"

/** 内核设置页的路由（不属于任何插件）。 */
const val SETTINGS_ROUTE: String = "__settings"

/** 设置页展示的插件信息快照。 */
data class PluginInfo(
    val id: PluginId,
    val name: String,
    val description: String,
    val version: String,
    val state: PluginState,
    val settings: List<SettingSpec>,
) {
    val enabled: Boolean get() = state == PluginState.ENABLED
}

/** 按插件归属集中管理事件订阅，停用时批量取消。 */
class SubscriptionTracker {

    private val byPlugin = mutableMapOf<String, MutableList<Subscription>>()
    private val lock = Any()

    fun track(pluginId: PluginId, subscription: Subscription) {
        synchronized(lock) {
            byPlugin.getOrPut(pluginId.value) { mutableListOf() }.add(subscription)
        }
    }

    fun cancelAll(pluginId: PluginId) {
        val list = synchronized(lock) { byPlugin.remove(pluginId.value) } ?: return
        list.forEach { it.cancel() }
    }
}
