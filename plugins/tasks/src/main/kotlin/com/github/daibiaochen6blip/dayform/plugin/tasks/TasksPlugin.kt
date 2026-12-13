package com.github.daibiaochen6blip.dayform.plugin.tasks

import android.content.Context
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
import com.github.daibiaochen6blip.dayform.plugin.tasks.data.TaskItem
import com.github.daibiaochen6blip.dayform.plugin.tasks.data.TasksAgendaProvider
import com.github.daibiaochen6blip.dayform.plugin.tasks.data.TasksDatabaseProvider
import com.github.daibiaochen6blip.dayform.plugin.tasks.data.TasksRepository
import com.github.daibiaochen6blip.dayform.plugin.tasks.data.TasksSqliteHandle
import com.github.daibiaochen6blip.dayform.plugin.tasks.ui.TaskScheduler
import com.github.daibiaochen6blip.dayform.plugin.tasks.ui.TasksScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Plugin(
    id = TasksPlugin.ID,
    name = "任务",
    version = "1.1.0",
    description = "待办、截止时间、重复与提醒",
)
class TasksPlugin : AbstractPlugin() {

    override val pluginId: PluginId = PluginId(ID)
    override val pluginName: String = "任务"
    override val pluginVersion: Version = Version.parse("1.1.0")
    override val pluginDescription: String = "待办、截止时间、重复与提醒"

    private var repository: TasksRepository? = null
    private var agendaService: AgendaService? = null
    private var appContext: Context? = null
    private var scope: CoroutineScope? = null

    private val databaseProvider = TasksDatabaseProvider()

    private val scheduler = object : TaskScheduler {
        override fun schedule(task: TaskItem) {
            val context = appContext ?: return
            val at = task.remindAt ?: return
            TaskReminders.ensureChannel(context)
            TaskReminders.schedule(context, task.id, task.title, at)
        }

        override fun cancel(taskId: Long) {
            appContext?.let { TaskReminders.cancel(it, taskId) }
        }
    }

    override fun registerDatabase(registrar: DatabaseRegistrar) {
        registrar.register(databaseProvider)
    }

    override fun initialize(context: PluginContext) {
        val handle: DatabaseHandle = context.database.handle()
        if (handle !is TasksSqliteHandle) {
            context.logger.e("任务模块打开了不符合预期的数据库")
            return
        }
        appContext = databaseProvider.appContext
        agendaService = context.agenda
        val repo = TasksRepository(handle) { context.agenda.notifyChanged() }
        repository = repo
        val job = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = job
        job.launch {
            repo.refresh()
            // 把任务投影给内核：日历、成长、记录都从这里读，跨插件不再存标题当外键
            context.agenda.register(TasksAgendaProvider(repo))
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
                screen = ComposePluginScreen { nav, _ ->
                    val repo = repository
                    val agenda = agendaService
                    if (repo == null || agenda == null) {
                        DfPlaceholder(
                            title = "任务这一页暂时打不开",
                            message = "任务数据没能加载。回到这一页会再试一次；你的数据没有丢。",
                        )
                    } else {
                        TasksScreen(
                            nav = nav,
                            repository = repo,
                            agenda = agenda,
                            scheduler = scheduler,
                        )
                    }
                },
            ),
        )
    }

    override fun onEnable(context: PluginContext) {
        // 闹钟在重启后会丢，回到应用时把还有效的提醒重新排一遍
        repository?.cached()
            ?.filter { it.remindAt != null && it.remindAt > System.currentTimeMillis() && !it.done }
            ?.forEach { scheduler.schedule(it) }
    }

    override fun onDisable(context: PluginContext) {
        context.agenda.unregister(pluginId.value)
        repository?.cached()?.forEach { scheduler.cancel(it.id) }
        context.logger.d("任务模块已停用，数据保留")
    }

    override fun dispose() {
        repository = null
        agendaService = null
        appContext = null
        scope = null
    }

    companion object {
        const val ID = "tasks"
        const val ROUTE = "tasks"
    }
}

/** 插件清单里的登记项；内核只依赖 [PluginSupplier]。 */
class TasksPluginSupplier : PluginSupplier {
    override val pluginId: PluginId = PluginId(TasksPlugin.ID)
    override val declaredVersion: String = "1.1.0"
    override fun create(): com.github.daibiaochen6blip.dayform.core.api.plugin.Plugin = TasksPlugin()
}
