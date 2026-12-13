package com.github.daibiaochen6blip.dayform.plugin.growth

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
import com.github.daibiaochen6blip.dayform.plugin.growth.data.GrowthDatabaseProvider
import com.github.daibiaochen6blip.dayform.plugin.growth.data.GrowthRepository
import com.github.daibiaochen6blip.dayform.plugin.growth.data.GrowthSqliteHandle
import com.github.daibiaochen6blip.dayform.plugin.growth.ui.GrowthScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Plugin(
    id = GrowthPlugin.ID,
    name = "成长",
    version = "1.1.0",
    description = "习惯、专注与目标",
)
class GrowthPlugin : AbstractPlugin() {

    override val pluginId: PluginId = PluginId(ID)
    override val pluginName: String = "成长"
    override val pluginVersion: Version = Version.parse("1.1.0")
    override val pluginDescription: String = "习惯、专注与目标"

    private var repository: GrowthRepository? = null
    private var scope: CoroutineScope? = null

    override fun registerDatabase(registrar: DatabaseRegistrar) {
        registrar.register(GrowthDatabaseProvider())
    }

    override fun initialize(context: PluginContext) {
        val handle: DatabaseHandle = context.database.handle()
        if (handle !is GrowthSqliteHandle) {
            context.logger.e("成长模块打开了不符合预期的数据库")
            return
        }
        val repo = GrowthRepository(handle)
        repository = repo
        val job = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = job
        job.launch { repo.refresh() }
        // 任务完成率归任务页所有，成长页只统计习惯、专注和目标，同一个数字不再两处计算
    }

    override fun registerNavigation(registrar: NavigationRegistrar) {
        registrar.page(
            NavigationEntry(
                route = ROUTE,
                title = "成长",
                icon = IconSpec(IconKeys.GROWTH),
                group = NavGroup.PRIMARY,
                order = 30,
                pinned = true,
                screen = ComposePluginScreen { nav, _ ->
                    val repo = repository
                    if (repo == null) {
                        DfPlaceholder(
                            title = "成长这一页暂时打不开",
                            message = "成长数据没能加载。回到这一页会再试一次；你的数据没有丢。",
                        )
                    } else {
                        GrowthScreen(nav = nav, repository = repo)
                    }
                },
            ),
        )
    }

    override fun onDisable(context: PluginContext) {
        context.logger.d("成长模块已停用，数据保留")
    }

    override fun dispose() {
        repository = null
        scope = null
    }

    companion object {
        const val ID = "growth"
        const val ROUTE = "growth"
    }
}

/** 插件清单里的登记项；内核只依赖 [PluginSupplier]。 */
class GrowthPluginSupplier : PluginSupplier {
    override val pluginId: PluginId = PluginId(GrowthPlugin.ID)
    override val declaredVersion: String = "1.1.0"
    override fun create(): com.github.daibiaochen6blip.dayform.core.api.plugin.Plugin = GrowthPlugin()
}
