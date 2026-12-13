package com.github.daibiaochen6blip.dayform.core.kernel

import com.github.daibiaochen6blip.dayform.core.api.nav.NavigationEntry
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 内核持有唯一导航容器与唯一当前路由，插件只提交描述。
 * 停用插件时调用 [unregisterAll] 即可让入口自动消失。
 */
class NavigationManager {

    private class Registered(
        val entry: NavigationEntry,
        val pluginId: PluginId,
        var visible: Boolean = true,
    )

    private val registered = LinkedHashMap<String, Registered>()
    private val lock = Any()

    private val _entries = MutableStateFlow<List<NavigationEntry>>(emptyList())
    val entries: StateFlow<List<NavigationEntry>> = _entries.asStateFlow()

    private val _currentRoute = MutableStateFlow<String?>(null)
    val currentRoute: StateFlow<String?> = _currentRoute.asStateFlow()

    fun register(entry: NavigationEntry, pluginId: PluginId) {
        synchronized(lock) { registered[entry.route] = Registered(entry, pluginId) }
        publish()
    }

    fun unregisterAll(pluginId: PluginId) {
        synchronized(lock) {
            registered.entries.removeAll { it.value.pluginId == pluginId }
        }
        publish()
    }

    fun setVisible(route: String, visible: Boolean) {
        synchronized(lock) {
            registered[route]?.visible = visible
        }
        publish()
    }

    fun navigate(route: String) {
        _currentRoute.value = route
    }

    fun entriesSnapshot(): List<NavigationEntry> = _entries.value

    fun currentRouteValue(): String? = _currentRoute.value

    private fun publish() {
        val snapshot = synchronized(lock) {
            registered.values
                .filter { it.visible }
                .sortedWith(
                    compareBy<Registered>(
                        { it.entry.group.ordinal },
                        { it.entry.order },
                        { it.entry.title },
                    ),
                )
                .map { it.entry }
        }
        _entries.value = snapshot
    }
}
