package com.github.daibiaochen6blip.dayform.core.api.event

import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginId
import java.util.UUID

/** 所有事件的公共契约。事件必须不可变、禁止携带 Context/View。 */
interface PluginEvent {
    val eventId: String
    val occurredAt: Long
    val sourcePluginId: PluginId
}

/** 便捷基类，自动填充 eventId 与 occurredAt。 */
abstract class AbstractPluginEvent : PluginEvent {
    override val eventId: String = UUID.randomUUID().toString()
    override val occurredAt: Long = System.currentTimeMillis()
}

/** 插件注册事件订阅的通道。订阅随插件停用自动取消。 */
interface EventRegistrar {
    fun <T : PluginEvent> on(type: Class<T>, handler: (T) -> Unit)
}

/** 类型安全的便利写法：registrar.on<TodoCreatedEvent> { ... } */
inline fun <reified T : PluginEvent> EventRegistrar.on(noinline handler: (T) -> Unit) {
    on(T::class.java, handler)
}
