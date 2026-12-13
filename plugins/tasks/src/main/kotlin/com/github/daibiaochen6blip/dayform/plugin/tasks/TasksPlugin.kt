package com.github.daibiaochen6blip.dayform.plugin.tasks

import com.github.daibiaochen6blip.dayform.core.api.annotation.Plugin
import com.github.daibiaochen6blip.dayform.core.api.context.PluginContext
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
import com.github.daibiaochen6blip.dayform.plugin.tasks.data.TasksAgendaProvider
import com.github.daibiaochen6blip.dayform.plugin.tasks.data.TasksDatabaseProvider
import com.github.daibiaochen6blip.dayform.plugin.tasks.data.TasksRepository
import com.github.daibiaochen6blip.dayform.plugin.tasks.data.TasksSqliteHandle
import com.github.daibiaochen6blip.dayform.plugin.tasks.ui.TasksScreen

@Plugin(
    id = TasksPlugin.ID,
    name = "任务",
    version = "1.0.0",
    description = "集中管理要做的事：分类、优先级、截止时间、重复与提醒",
)
class TasksPlugin : AbstractPlugin() {

    override val pluginId: PluginId = PluginId(ID)
    override val pluginName: String = "任务"
    override val pluginVersion: Version = Version.parse("1.0.0")
    override val pluginDescription: String = "集中管理要做的事：分类、优先级、截止时间、重复与提醒"

    private var repository: TasksRepository? = null

    override fun registerDatabase(registrar: DatabaseRegistrar) {
        registrar.register(TasksDatabaseProvider())
    }

    override fun initialize(context: PluginContext) {
        val handle = context.database.handle()
        if (handle is TasksSqliteHandle) {
            val repo = TasksRepository(handle)
            repository = repo
            // 把任务投影给内核，日历与成长页面据此显示"当天任务"和完成率
            context.agenda.register(pluginId.value, TasksAgendaProvider(repo))
        } else {
            context.logger.e("任务数据库句柄类型不符合预期")
        }
    }

    override fun registerNavigation(registrar: NavigationRegistrar) {
        registrar.page(
            NavigationEntry(
                route = ROUTE,
                title = "任务",
                icon = IconSpec(IconKeys.TASKS),
                group = NavGroup.PRIMARY,
                order = 10,
                pinned = true,
                screen = ComposePluginScreen {
                    val repo = repository
                    if (repo == null) {
                        DfPlaceholder(
                            title = "任务数据未就绪",
                            message = "数据库没有成功打开，重启应用后仍未恢复请查看日志",
                        )
                    } else {
                        TasksScreen(repository = repo)
                    }
                },
            ),
        )
    }

    override fun onEnable(context: PluginContext) {
        context.logger.d("任务插件已启用")
    }

    override fun onDisable(context: PluginContext) {
        context.agenda.unregister(pluginId.value)
        context.logger.d("任务插件已停用，数据保留")
    }

    override fun dispose() {
        repository = null
    }

    companion object {
        const val ID = "tasks"
        const val ROUTE = "tasks"
    }
}

/** 插件清单里的登记项；内核只依赖 [PluginSupplier]。 */
class TasksPluginSupplier : PluginSupplier {
    override val pluginId: PluginId = PluginId(TasksPlugin.ID)
    override val declaredVersion: String = "1.0.0"
    override fun create(): com.github.daibiaochen6blip.dayform.core.api.plugin.Plugin = TasksPlugin()
}
