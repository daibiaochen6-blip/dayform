package com.github.daibiaochen6blip.dayform.plugin.todo

import com.github.daibiaochen6blip.dayform.core.api.annotation.Plugin
import com.github.daibiaochen6blip.dayform.core.api.context.PluginContext
import com.github.daibiaochen6blip.dayform.core.api.database.DatabaseRegistrar
import com.github.daibiaochen6blip.dayform.core.api.event.EventRegistrar
import com.github.daibiaochen6blip.dayform.core.api.event.TodoCompletedEvent
import com.github.daibiaochen6blip.dayform.core.api.event.TodoCreatedEvent
import com.github.daibiaochen6blip.dayform.core.api.event.TodoDeletedEvent
import com.github.daibiaochen6blip.dayform.core.api.event.on
import com.github.daibiaochen6blip.dayform.core.api.nav.IconSpec
import com.github.daibiaochen6blip.dayform.core.api.nav.NavGroup
import com.github.daibiaochen6blip.dayform.core.api.nav.NavigationEntry
import com.github.daibiaochen6blip.dayform.core.api.nav.NavigationRegistrar
import com.github.daibiaochen6blip.dayform.core.api.plugin.AbstractPlugin
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginId
import com.github.daibiaochen6blip.dayform.core.api.plugin.Version
import com.github.daibiaochen6blip.dayform.core.ui.ComposePluginScreen
import com.github.daibiaochen6blip.dayform.plugin.todo.data.TodoDatabaseProvider
import com.github.daibiaochen6blip.dayform.plugin.todo.data.TodoItem
import com.github.daibiaochen6blip.dayform.plugin.todo.data.TodoRepository
import com.github.daibiaochen6blip.dayform.plugin.todo.data.TodoSqliteHandle
import com.github.daibiaochen6blip.dayform.plugin.todo.ui.TodoScreen

@Plugin(
    id = "todo",
    name = "待办",
    version = "1.0.0",
    description = "最简待办清单：新增、完成、删除，数据存在插件自己的库里",
)
class TodoPlugin : AbstractPlugin() {

    override val pluginId: PluginId = PluginId(ID)
    override val pluginName: String = "待办"
    override val pluginVersion: Version = Version.parse("1.0.0")
    override val pluginDescription: String = "最简待办清单：新增、完成、删除，数据存在插件自己的库里"

    private var context: PluginContext? = null
    private var repository: TodoRepository? = null

    override fun registerDatabase(registrar: DatabaseRegistrar) {
        registrar.register(TodoDatabaseProvider())
    }

    override fun registerEvents(registrar: EventRegistrar) {
        // 订阅一个跨插件事件，证明插件之间只靠事件通信
        registrar.on<TodoCreatedEvent> { event ->
            context?.logger?.d("本插件发布了待办: ${event.title}")
        }
    }

    override fun initialize(context: PluginContext) {
        this.context = context
        val handle = context.database.handle()
        if (handle is TodoSqliteHandle) {
            repository = TodoRepository(handle)
        } else {
            context.logger.e("待办数据库句柄类型不符合预期")
        }
    }

    override fun registerNavigation(registrar: NavigationRegistrar) {
        registrar.page(
            NavigationEntry(
                route = ROUTE,
                title = "待办",
                icon = IconSpec("todo"),
                group = NavGroup.PRIMARY,
                order = 10,
                screen = ComposePluginScreen {
                    val repo = repository
                    if (repo == null) {
                        com.github.daibiaochen6blip.dayform.core.ui.EmptyState(
                            title = "数据库尚未就绪",
                            description = "请到设置里重新启用待办插件",
                        )
                    } else {
                        TodoScreen(
                            repository = repo,
                            onCreate = ::onTodoCreated,
                            onComplete = ::onTodoCompleted,
                        )
                    }
                },
            ),
        )
    }

    private fun onTodoCreated(item: TodoItem) {
        val ctx = context ?: return
        ctx.events.publish(
            TodoCreatedEvent(todoId = item.id, title = item.title, sourcePluginId = pluginId),
        )
    }

    private fun onTodoCompleted(item: TodoItem) {
        val ctx = context ?: return
        ctx.events.publish(
            TodoCompletedEvent(todoId = item.id, title = item.title, sourcePluginId = pluginId),
        )
    }

    @Suppress("unused")
    private fun onTodoDeleted(item: TodoItem) {
        val ctx = context ?: return
        ctx.events.publish(TodoDeletedEvent(todoId = item.id, sourcePluginId = pluginId))
    }

    override fun onEnable(context: PluginContext) {
        context.logger.d("待办插件已启用")
    }

    override fun onDisable(context: PluginContext) {
        context.logger.d("待办插件已停用，数据保留")
    }

    override fun dispose() {
        repository = null
        context = null
    }

    companion object {
        const val ID = "todo"
        const val ROUTE = "todo"
    }
}
