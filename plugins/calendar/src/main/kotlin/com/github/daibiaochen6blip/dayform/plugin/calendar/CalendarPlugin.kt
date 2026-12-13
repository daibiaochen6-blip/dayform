package com.github.daibiaochen6blip.dayform.plugin.calendar

import com.github.daibiaochen6blip.dayform.core.api.annotation.Plugin
import com.github.daibiaochen6blip.dayform.core.api.context.PluginContext
import com.github.daibiaochen6blip.dayform.core.api.database.DatabaseRegistrar
import com.github.daibiaochen6blip.dayform.core.api.nav.IconKeys
import com.github.daibiaochen6blip.dayform.core.api.nav.IconSpec
import com.github.daibiaochen6blip.dayform.core.api.nav.NavGroup
import com.github.daibiaochen6blip.dayform.core.api.nav.NavigationEntry
import com.github.daibiaochen6blip.dayform.core.api.nav.NavigationRegistrar
import com.github.daibiaochen6blip.dayform.core.api.plugin.AbstractPlugin
import com.github.daibiaochen6blip.dayform.core.api.plugin.Plugin
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginId
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginSupplier
import com.github.daibiaochen6blip.dayform.core.api.plugin.Version
import com.github.daibiaochen6blip.dayform.core.ui.ComposePluginScreen
import com.github.daibiaochen6blip.dayform.core.ui.DfPlaceholder
import com.github.daibiaochen6blip.dayform.plugin.calendar.data.CalendarDatabaseProvider
import com.github.daibiaochen6blip.dayform.plugin.calendar.data.CalendarRepository
import com.github.daibiaochen6blip.dayform.plugin.calendar.data.CalendarSqliteHandle
import com.github.daibiaochen6blip.dayform.plugin.calendar.ui.CalendarScreen

@Plugin(
    id = CalendarPlugin.ID,
    name = "日历",
    version = "1.0.0",
    description = "月/周视图、时间块、事件、纪念日与 D-Day 倒数",
)
class CalendarPlugin : AbstractPlugin() {

    override val pluginId: PluginId = PluginId(ID)
    override val pluginName: String = "日历"
    override val pluginVersion: Version = Version.parse("1.0.0")
    override val pluginDescription: String = "月/周视图、时间块、事件、纪念日与 D-Day 倒数"

    private var repository: CalendarRepository? = null
    private var context: PluginContext? = null

    override fun registerDatabase(registrar: DatabaseRegistrar) {
        registrar.register(CalendarDatabaseProvider())
    }

    override fun initialize(context: PluginContext) {
        this.context = context
        val handle = context.database.handle()
        if (handle is CalendarSqliteHandle) {
            repository = CalendarRepository(handle)
        } else {
            context.logger.e("日历数据库句柄类型不符合预期")
        }
    }

    override fun registerNavigation(registrar: NavigationRegistrar) {
        registrar.page(
            NavigationEntry(
                route = ROUTE,
                title = "日历",
                icon = IconSpec(IconKeys.CALENDAR),
                group = NavGroup.PRIMARY,
                order = 20,
                pinned = true,
                screen = ComposePluginScreen {
                    val repo = repository
                    val ctx = context
                    if (repo == null || ctx == null) {
                        DfPlaceholder(
                            title = "日历数据未就绪",
                            message = "数据库没有成功打开，重启应用后仍未恢复请查看日志",
                        )
                    } else {
                        CalendarScreen(repository = repo, agenda = ctx.agenda)
                    }
                },
            ),
        )
    }

    override fun onEnable(context: PluginContext) {
        context.logger.d("日历插件已启用")
    }

    override fun dispose() {
        repository = null
        context = null
    }

    companion object {
        const val ID = "calendar"
        const val ROUTE = "calendar"
    }
}

class CalendarPluginSupplier : PluginSupplier {
    override val pluginId: PluginId = PluginId(CalendarPlugin.ID)
    override val declaredVersion: String = "1.0.0"
    override fun create(): Plugin = CalendarPlugin()
}
