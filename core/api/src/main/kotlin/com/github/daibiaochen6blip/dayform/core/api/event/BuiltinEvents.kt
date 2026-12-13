package com.github.daibiaochen6blip.dayform.core.api.event

import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginId

/**
 * 内核内置事件。生产方与消费方互不依赖，只依赖这些定义。
 */
data class TodoCreatedEvent(
    val todoId: Long,
    val title: String,
    override val sourcePluginId: PluginId,
) : AbstractPluginEvent()

data class TodoCompletedEvent(
    val todoId: Long,
    val title: String,
    override val sourcePluginId: PluginId,
) : AbstractPluginEvent()

data class TodoDeletedEvent(
    val todoId: Long,
    override val sourcePluginId: PluginId,
) : AbstractPluginEvent()

data class DateSelectedEvent(
    val epochDay: Long,
    override val sourcePluginId: PluginId,
) : AbstractPluginEvent()

data class PluginEnabledEvent(
    val target: PluginId,
    override val sourcePluginId: PluginId,
) : AbstractPluginEvent()

data class PluginDisabledEvent(
    val target: PluginId,
    override val sourcePluginId: PluginId,
) : AbstractPluginEvent()

data class PluginDataClearedEvent(
    val target: PluginId,
    override val sourcePluginId: PluginId,
) : AbstractPluginEvent()

data class ThemeChangedEvent(
    val dark: Boolean,
    override val sourcePluginId: PluginId,
) : AbstractPluginEvent()

data class KernelReadyEvent(
    val pluginCount: Int,
    override val sourcePluginId: PluginId,
) : AbstractPluginEvent()
