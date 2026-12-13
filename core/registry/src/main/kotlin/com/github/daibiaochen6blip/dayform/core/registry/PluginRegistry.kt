package com.github.daibiaochen6blip.dayform.core.registry

import com.github.daibiaochen6blip.dayform.core.api.plugin.Plugin
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginId
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginPriority
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginState
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginSupplier
import com.github.daibiaochen6blip.dayform.core.api.plugin.Version

/** 注册中心内的一条记录。 */
class RegisteredPlugin(
    val supplier: PluginSupplier,
    val plugin: Plugin,
) {
    var state: PluginState = PluginState.DISCOVERED
        internal set
}

/**
 * 纯 JVM 注册中心：发现、身份校验、依赖/冲突/循环检测、状态机、启动排序。
 * 内核只负责编排，领域规则全部在这里，因此可以离线单测。
 */
class PluginRegistry {

    private val plugins = LinkedHashMap<String, RegisteredPlugin>()
    private val problems = mutableListOf<String>()

    fun register(supplier: PluginSupplier): Boolean {
        val plugin = runCatching { supplier.create() }.getOrElse { error ->
            problems += "插件 ${supplier.pluginId} 实例化失败: ${error.message}"
            return false
        }
        if (plugin.pluginId != supplier.pluginId) {
            problems += "IdentityMismatch: 声明 ${supplier.pluginId} 与实际 ${plugin.pluginId} 不一致"
            return false
        }
        if (plugins.containsKey(plugin.pluginId.value)) {
            problems += "重复的插件 id: ${plugin.pluginId}"
            return false
        }
        if (plugin.minKernelVersion > Version.KERNEL) {
            problems += "插件 ${plugin.pluginId} 要求内核 ${plugin.minKernelVersion}，当前 ${Version.KERNEL}"
            return false
        }
        val record = RegisteredPlugin(supplier, plugin)
        record.state = PluginState.REGISTERED
        plugins[plugin.pluginId.value] = record
        return true
    }

    fun all(): List<RegisteredPlugin> = plugins.values.toList()

    fun get(id: PluginId): RegisteredPlugin? = plugins[id.value]

    fun problems(): List<String> = problems.toList()

    /** 依赖是否存在、冲突是否同时启用。返回全部问题描述。 */
    fun validate(): List<String> {
        val issues = mutableListOf<String>()
        plugins.values.forEach { record ->
            val plugin = record.plugin
            plugin.pluginDependencies.forEach { dep ->
                if (!plugins.containsKey(dep.value)) {
                    issues += "插件 ${plugin.pluginId} 依赖的 ${dep} 不存在"
                }
            }
            plugin.conflictingPlugins.forEach { conflict ->
                if (plugins.containsKey(conflict.value)) {
                    issues += "插件 ${plugin.pluginId} 与 ${conflict} 互斥"
                }
            }
        }
        detectCycles().forEach { cycle ->
            issues += "检测到循环依赖: ${cycle.joinToString(" -> ") { it.value }}"
        }
        return issues
    }

    /** DFS 精确找环，返回每个环的路径。 */
    private fun detectCycles(): List<List<PluginId>> {
        val cycles = mutableListOf<List<PluginId>>()
        val visited = mutableSetOf<String>()
        val stack = mutableListOf<String>()

        fun walk(id: PluginId) {
            if (stack.contains(id.value)) {
                val start = stack.indexOf(id.value)
                cycles += stack.subList(start, stack.size).map { PluginId(it) }
                return
            }
            if (!visited.add(id.value)) return
            val record = plugins[id.value] ?: return
            stack.add(id.value)
            record.plugin.pluginDependencies.forEach { dep -> walk(dep) }
            stack.removeAt(stack.size - 1)
        }

        plugins.keys.forEach { walk(PluginId(it)) }
        return cycles
    }

    /**
     * Kahn 拓扑排序：依赖先启动；同层按 priority 再按 id 保持稳定。
     */
    fun startupOrder(): List<PluginId> {
        val remaining = plugins.keys.toMutableSet()
        val result = mutableListOf<PluginId>()

        while (remaining.isNotEmpty()) {
            val ready = remaining
                .mapNotNull { plugins[it] }
                .filter { record ->
                    record.plugin.pluginDependencies.none { it.value in remaining }
                }
            if (ready.isEmpty()) {
                // 存在环，剩下的一并返回，由调用方依据 validate() 报告
                remaining.forEach { result += PluginId(it) }
                break
            }
            val next = ready.minWithOrNull(
                compareBy<RegisteredPlugin> { it.plugin.priority.rank() }
                    .thenBy { it.plugin.pluginId.value },
            ) ?: break
            result += next.plugin.pluginId
            remaining.remove(next.plugin.pluginId.value)
        }
        return result
    }

    fun transition(id: PluginId, target: PluginState) {
        val record = plugins[id.value]
            ?: throw IllegalStateException("插件 $id 未注册")
        val allowed = ALLOWED_TRANSITIONS[record.state] ?: emptySet()
        if (target !in allowed) {
            throw IllegalStateException("非法状态迁移: ${record.state} -> $target (插件 $id)")
        }
        record.state = target
    }

    private fun PluginPriority.rank(): Int = when (this) {
        PluginPriority.HIGH -> 0
        PluginPriority.NORMAL -> 1
        PluginPriority.LOW -> 2
    }

    private companion object {
        val ALLOWED_TRANSITIONS: Map<PluginState, Set<PluginState>> = mapOf(
            PluginState.DISCOVERED to setOf(PluginState.REGISTERED),
            PluginState.REGISTERED to setOf(
                PluginState.INITIALIZED,
                PluginState.DISABLED,
                PluginState.ERROR,
            ),
            PluginState.INITIALIZED to setOf(
                PluginState.ENABLED,
                PluginState.DISABLED,
                PluginState.ERROR,
            ),
            PluginState.ENABLED to setOf(
                PluginState.DISABLED,
                PluginState.DISPOSED,
                PluginState.ERROR,
            ),
            PluginState.DISABLED to setOf(
                PluginState.ENABLED,
                PluginState.DISPOSED,
                PluginState.ERROR,
            ),
            PluginState.ERROR to setOf(
                PluginState.DISPOSED,
                PluginState.REGISTERED,
            ),
            PluginState.DISPOSED to emptySet(),
        )
    }
}
