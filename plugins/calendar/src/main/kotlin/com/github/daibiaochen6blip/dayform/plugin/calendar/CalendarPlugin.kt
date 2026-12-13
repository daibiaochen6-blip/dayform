package com.github.daibiaochen6blip.dayform.plugin.calendar

import com.github.daibiaochen6blip.dayform.core.api.agenda.AgendaService
import com.github.daibiaochen6blip.dayform.core.api.annotation.Plugin
import com.github.daibiaochen6blip.dayform.core.api.context.PluginContext
import com.github.daibiaochen6blip.dayform.core.api.database.DatabaseHandle
import com.github.daibiaochen6blip.dayform.core.api.database.DatabaseRegistrar
import com.github.daibiaochen6blip.dayform.core.api.nav.IconKeys
import com.github.daibiaochen6blip.dayform.core.api.nav.IconSpec
import com.github.daibiaochen6blip.dayform.core.api.nav.NavGroup
import com.github.daibiaochen6blip.dayform.core.api.nav.NavigationEntry
import com.github.daibiaochen6blip.dayform.core.api.nav.NavigationRegistrar
import com.github.daibiaochen6blip.dayform.core.api.plugin.AbstractPlugin
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginId
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginSupplier
import com.github.daibiaochen6blip.dayform.core.api.plugin.Version
import com.github.daibiaochen6blip.dayform.core.ui.ComposePluginScreen
import com.github.daibiaochen6blip.dayform.core.ui.DfPlaceholder
import com.github.daibiaochen6blip.dayform.plugin.calendar.data.CalendarAgendaProvider
import com.github.daibiaochen6blip.dayform.plugin.calendar.data.CalendarDatabaseProvider
import com.github.daibiaochen6blip.dayform.plugin.calendar.data.CalendarRepository
import com.github.daibiaochen6blip.dayform.plugin.calendar.data.CalendarSqliteHandle
import com.github.daibiaochen6blip.dayform.plugin.calendar.ui.CalendarScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Plugin(
    id = CalendarPlugin.ID,
    name = "日历",
    version = "1.1.0",
    description = "时间块、事件、倒数日与纪念日",
)
class CalendarPlugin : AbstractPlugin() {

    override val pluginId: PluginId = PluginId(ID)
    override val pluginName: String = "日历"
    override val pluginVersion: Version = Version.parse("1.1.0")
    override val pluginDescription: String = "时间块、事件、倒数日与纪念日"

    private var repository: CalendarRepository? = null
    private var agendaService: AgendaService? = null
    private var scope: CoroutineScope? = null

    override fun registerDatabase(registrar: DatabaseRegistrar) {
        registrar.register(CalendarDatabaseProvider())
    }

    override fun initialize(context: PluginContext) {
        val handle: DatabaseHandle = context.database.handle()
        if (handle !is CalendarSqliteHandle) {
            context.logger.e("日历模块打开了不符合预期的数据库")
            return
        }
        agendaService = context.agenda
        val repo = CalendarRepository(handle) { context.agenda.notifyChanged() }
        repository = repo
        val job = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = job
        job.launch {
            repo.refresh()
            // 日历也注册到同一个视图：四个页面读"某一天有什么"时不会各算一遍
            context.agenda.register(CalendarAgendaProvider(repo))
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
                screen = ComposePluginScreen { nav, _ ->
                    val repo = repository
                    val agenda = agendaService
                    if (repo == null || agenda == null) {
                        DfPlaceholder(
                            title = "日历这一页暂时打不开",
                            message = "日历数据没能加载。回到这一页会再试一次；你的数据没有丢。",
                        )
                    } else {
                        CalendarScreen(nav = nav, repository = repo, agenda = agenda)
                    }
                },
            ),
        )
    }

    override fun onDisable(context: PluginContext) {
        context.agenda.unregister(pluginId.value)
        context.logger.d("日历模块已停用，数据保留")
    }

    override fun dispose() {
        repository = null
        agendaService = null
        scope = null
    }

    companion object {
        const val ID = "calendar"
        const val ROUTE = "calendar"
    }
}

/** 插件清单里的登记项；内核只依赖 [PluginSupplier]。 */
class CalendarPluginSupplier : PluginSupplier {
    override val pluginId: PluginId = PluginId(CalendarPlugin.ID)
    override val declaredVersion: String = "1.1.0"
    override fun create(): com.github.daibiaochen6blip.dayform.core.api.plugin.Plugin = CalendarPlugin()
}
