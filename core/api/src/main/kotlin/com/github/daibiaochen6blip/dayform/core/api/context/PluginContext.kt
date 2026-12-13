package com.github.daibiaochen6blip.dayform.core.api.context

import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaService
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginId
import com.github.daibiaochen6blip.dayform.core.api.service.DatabaseService
import com.github.daibiaochen6blip.dayform.core.api.service.EventBusService
import com.github.daibiaochen6blip.dayform.core.api.service.Logger
import com.github.daibiaochen6blip.dayform.core.api.service.NavigationService
import com.github.daibiaochen6blip.dayform.core.api.service.PermissionService
import com.github.daibiaochen6blip.dayform.core.api.service.SettingsService
import com.github.daibiaochen6blip.dayform.core.api.service.UIService

/**
 * 插件唯一的入口。所有服务视图都已带上本插件命名空间。
 */
interface PluginContext {
    val pluginId: PluginId
    val navigation: NavigationService
    val events: EventBusService
    val database: DatabaseService
    val permissions: PermissionService
    val settings: SettingsService
    val ui: UIService
    /** 跨插件只读的"日期上的事"视图：任务插件写入，日历/成长读取。 */
    val agenda: AgendaService
    val logger: Logger
}
