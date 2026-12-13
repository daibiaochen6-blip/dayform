package com.github.daibiaochen6blip.dayform.plugin.journal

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
import com.github.daibiaochen6blip.dayform.plugin.journal.data.JournalDatabaseProvider
import com.github.daibiaochen6blip.dayform.plugin.journal.data.JournalRepository
import com.github.daibiaochen6blip.dayform.plugin.journal.data.JournalSqliteHandle
import com.github.daibiaochen6blip.dayform.plugin.journal.ui.JournalScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Plugin(
    id = JournalPlugin.ID,
    name = "记录",
    version = "1.1.0",
    description = "备忘录、标签与关联",
)
class JournalPlugin : AbstractPlugin() {

    override val pluginId: PluginId = PluginId(ID)
    override val pluginName: String = "记录"
    override val pluginVersion: Version = Version.parse("1.1.0")
    override val pluginDescription: String = "备忘录、标签与关联"

    private var repository: JournalRepository? = null
    private var agendaService: AgendaService? = null
    private var scope: CoroutineScope? = null

    override fun registerDatabase(registrar: DatabaseRegistrar) {
        registrar.register(JournalDatabaseProvider())
    }

    override fun initialize(context: PluginContext) {
        val handle: DatabaseHandle = context.database.handle()
        if (handle !is JournalSqliteHandle) {
            context.logger.e("记录模块打开了不符合预期的数据库")
            return
        }
        agendaService = context.agenda
        val repo = JournalRepository(handle)
        repository = repo
        val job = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = job
        job.launch { repo.refresh() }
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
                screen = ComposePluginScreen { nav, _ ->
                    val repo = repository
                    val agenda = agendaService
                    if (repo == null || agenda == null) {
                        DfPlaceholder(
                            title = "记录这一页暂时打不开",
                            message = "记录数据没能加载。回到这一页会再试一次；你的数据没有丢。",
                        )
                    } else {
                        JournalScreen(nav = nav, repository = repo, agenda = agenda)
                    }
                },
            ),
        )
    }

    override fun onDisable(context: PluginContext) {
        context.logger.d("记录模块已停用，数据保留")
    }

    override fun dispose() {
        repository = null
        agendaService = null
        scope = null
    }

    companion object {
        const val ID = "journal"
        const val ROUTE = "journal"
    }
}

/** 插件清单里的登记项；内核只依赖 [PluginSupplier]。 */
class JournalPluginSupplier : PluginSupplier {
    override val pluginId: PluginId = PluginId(JournalPlugin.ID)
    override val declaredVersion: String = "1.1.0"
    override fun create(): com.github.daibiaochen6blip.dayform.core.api.plugin.Plugin = JournalPlugin()
}
