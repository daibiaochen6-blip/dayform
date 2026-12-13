package com.github.daibiaochen6blip.dayform.core.eventbus

import com.github.daibiaochen6blip.dayform.core.api.event.PluginEvent
import com.github.daibiaochen6blip.dayform.core.api.service.Subscription

/**
 * 类型安全事件总线，纯 JVM 实现，可完全离线单元测试。
 *
 * - 按事件运行时类型分发；
 * - 同一派发链中重复出现同类型事件会被阻断，防止插件互相触发形成死循环；
 * - 订阅可单独取消，也可整体取消。
 */
class TypedEventBus {

    private class Entry(
        val type: Class<*>,
        val handler: (PluginEvent) -> Unit,
    ) {
        @Volatile
        var active: Boolean = true
    }

    private val lock = Any()
    private val entries = ArrayList<Entry>()

    private val dispatching = object : ThreadLocal<MutableSet<Class<*>>>() {
        override fun initialValue(): MutableSet<Class<*>> = HashSet()
    }

    fun <T : PluginEvent> subscribe(type: Class<T>, handler: (T) -> Unit): Subscription {
        @Suppress("UNCHECKED_CAST")
        val entry = Entry(type, handler as (PluginEvent) -> Unit)
        synchronized(lock) { entries.add(entry) }
        return Subscription {
            synchronized(lock) {
                entry.active = false
                entries.remove(entry)
            }
        }
    }

    fun publish(event: PluginEvent) {
        val stack = dispatching.get()
        val type = event.javaClass
        if (!stack.add(type)) {
            // 防循环：当前派发链里已经处理过同类型事件
            return
        }
        try {
            val snapshot = synchronized(lock) {
                entries.filter { it.active && it.type.isInstance(event) }
            }
            snapshot.forEach { entry ->
                if (entry.active) {
                    runCatching { entry.handler(event) }
                }
            }
        } finally {
            stack.remove(type)
        }
    }

    fun activeSubscriptionCount(): Int = synchronized(lock) { entries.count { it.active } }

    fun cancelAll() {
        synchronized(lock) {
            entries.forEach { it.active = false }
            entries.clear()
        }
    }
}
