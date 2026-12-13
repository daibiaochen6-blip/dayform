package com.github.daibiaochen6blip.dayform.plugin.journal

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
import com.github.daibiaochen6blip.dayform.plugin.journal.data.JournalDatabaseProvider
import com.github.daibiaochen6blip.dayform.plugin.journal.data.JournalRepository
import com.github.daibiaochen6blip.dayform.plugin.journal.data.JournalSqliteHandle
import com.github.daibiaochen6blip.dayform.plugin.journal.ui.JournalScreen

@Plugin(
    id = JournalPlugin.ID,
    name = "记录",
    version = "1.0.0",
    description = "备忘录：标签、搜索、收藏、时间排序，可关联日期与任务",
)
class JournalPlugin : AbstractPlugin() {

    override val pluginId: PluginId = PluginId(ID)
    override val pluginName: String = "记录"
    override val pluginVersion: Version = Version.parse("1.0.0")
    override val pluginDescription: String = "备忘录：标签、搜索、收藏、时间排序，可关联日期与任务"

    private var repository: JournalRepository? = null

    override fun registerDatabase(registrar: DatabaseRegistrar) {
        registrar.register(JournalDatabaseProvider())
    }

    override fun initialize(context: PluginContext) {
        val handle = context.database.handle()
        if (handle is JournalSqliteHandle) {
            repository = JournalRepository(handle)
        } else {
            context.logger.e("记录数据库句柄类型不符合预期")
        }
    }

    override fun registerNavigation(registrar: NavigationRegistrar) {
        registrar.page(
            NavigationEntry(
                route = ROUTE,
                title = "记录",
                icon = IconSpec(IconKeys.JOURNAL),
                group = NavGroup.PRIMARY,
                order = 40,
                pinned = true,
                screen = ComposePluginScreen {
                    val repo = repository
                    if (repo == null) {
                        DfPlaceholder(
                            title = "记录数据未就绪",
                            message = "数据库没有成功打开，重启应用后仍未恢复请查看日志",
                        )
                    } else {
                        JournalScreen(repository = repo)
                    }
                },
            ),
        )
    }

    override fun onEnable(context: PluginContext) {
        context.logger.d("记录插件已启用")
    }

    override fun dispose() {
        repository = null
    }

    companion object {
        const val ID = "journal"
        const val ROUTE = "journal"
    }
}

class JournalPluginSupplier : PluginSupplier {
    override val pluginId: PluginId = PluginId(JournalPlugin.ID)
    override val declaredVersion: String = "1.0.0"
    override fun create(): Plugin = JournalPlugin()
}
