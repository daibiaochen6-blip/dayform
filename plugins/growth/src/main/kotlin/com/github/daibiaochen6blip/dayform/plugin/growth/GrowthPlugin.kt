package com.github.daibiaochen6blip.dayform.plugin.growth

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
import com.github.daibiaochen6blip.dayform.plugin.growth.data.GrowthDatabaseProvider
import com.github.daibiaochen6blip.dayform.plugin.growth.data.GrowthRepository
import com.github.daibiaochen6blip.dayform.plugin.growth.data.GrowthSqliteHandle
import com.github.daibiaochen6blip.dayform.plugin.growth.ui.GrowthScreen

@Plugin(
    id = GrowthPlugin.ID,
    name = "成长",
    version = "1.0.0",
    description = "日/周/月统计、习惯打卡、番茄钟与目标进度",
)
class GrowthPlugin : AbstractPlugin() {

    override val pluginId: PluginId = PluginId(ID)
    override val pluginName: String = "成长"
    override val pluginVersion: Version = Version.parse("1.0.0")
    override val pluginDescription: String = "日/周/月统计、习惯打卡、番茄钟与目标进度"

    private var repository: GrowthRepository? = null
    private var context: PluginContext? = null

    override fun registerDatabase(registrar: DatabaseRegistrar) {
        registrar.register(GrowthDatabaseProvider())
    }

    override fun initialize(context: PluginContext) {
        this.context = context
        val handle = context.database.handle()
        if (handle is GrowthSqliteHandle) {
            repository = GrowthRepository(handle)
        } else {
            context.logger.e("成长数据库句柄类型不符合预期")
        }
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
                screen = ComposePluginScreen {
                    val repo = repository
                    val ctx = context
                    if (repo == null || ctx == null) {
                        DfPlaceholder(
                            title = "成长数据未就绪",
                            message = "数据库没有成功打开，重启应用后仍未恢复请查看日志",
                        )
                    } else {
                        GrowthScreen(repository = repo, agenda = ctx.agenda)
                    }
                },
            ),
        )
    }

    override fun onEnable(context: PluginContext) {
        context.logger.d("成长插件已启用")
    }

    override fun dispose() {
        repository = null
        context = null
    }

    companion object {
        const val ID = "growth"
        const val ROUTE = "growth"
    }
}

class GrowthPluginSupplier : PluginSupplier {
    override val pluginId: PluginId = PluginId(GrowthPlugin.ID)
    override val declaredVersion: String = "1.0.0"
    override fun create(): Plugin = GrowthPlugin()
}
