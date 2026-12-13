package com.github.daibiaochen6blip.dayform.plugin.sample

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.daibiaochen6blip.dayform.core.api.annotation.Plugin
import com.github.daibiaochen6blip.dayform.core.api.context.PluginContext
import com.github.daibiaochen6blip.dayform.core.api.event.EventRegistrar
import com.github.daibiaochen6blip.dayform.core.api.event.TodoCompletedEvent
import com.github.daibiaochen6blip.dayform.core.api.event.TodoCreatedEvent
import com.github.daibiaochen6blip.dayform.core.api.event.on
import com.github.daibiaochen6blip.dayform.core.api.nav.IconSpec
import com.github.daibiaochen6blip.dayform.core.api.nav.NavGroup
import com.github.daibiaochen6blip.dayform.core.api.nav.NavigationEntry
import com.github.daibiaochen6blip.dayform.core.api.nav.NavigationRegistrar
import com.github.daibiaochen6blip.dayform.core.api.plugin.AbstractPlugin
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginId
import com.github.daibiaochen6blip.dayform.core.api.plugin.Version
import com.github.daibiaochen6blip.dayform.core.api.settings.SettingsRegistrar
import com.github.daibiaochen6blip.dayform.core.ui.ComposePluginScreen
import com.github.daibiaochen6blip.dayform.core.ui.CoreCard
import com.github.daibiaochen6blip.dayform.core.ui.SectionHeader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 示例插件：不依赖待办插件的任何类，仅通过事件获得通知。
 */
@Plugin(
    id = "sample",
    name = "示例",
    version = "1.0.0",
    description = "参考实现：跨插件事件、设置项、页面注册",
)
class SamplePlugin : AbstractPlugin() {

    override val pluginId: PluginId = PluginId(ID)
    override val pluginName: String = "示例"
    override val pluginVersion: Version = Version.parse("1.0.0")
    override val pluginDescription: String = "参考实现：跨插件事件、设置项、页面注册"

    private var context: PluginContext? = null

    private val _lastMessage = MutableStateFlow("还没有收到其他插件的事件")
    val lastMessage: StateFlow<String> = _lastMessage.asStateFlow()

    override fun registerEvents(registrar: EventRegistrar) {
        registrar.on<TodoCreatedEvent> { event ->
            _lastMessage.value = "收到待办创建：${event.title}"
        }
        registrar.on<TodoCompletedEvent> { event ->
            _lastMessage.value = "收到待办完成：${event.title}"
        }
    }

    override fun registerSettings(registrar: SettingsRegistrar) {
        registrar.toggle(
            key = "show_hint",
            title = "显示页面说明",
            description = "控制示例页顶部的说明文字",
            defaultValue = true,
        )
    }

    override fun initialize(context: PluginContext) {
        this.context = context
        context.logger.d("示例插件初始化完成")
    }

    override fun registerNavigation(registrar: NavigationRegistrar) {
        registrar.page(
            NavigationEntry(
                route = ROUTE,
                title = "示例",
                icon = IconSpec("sample"),
                group = NavGroup.TOOLS,
                order = 90,
                screen = ComposePluginScreen { SampleScreen(plugin = this) },
            ),
        )
    }

    fun showHint(): Boolean = context?.settings?.getBoolean("show_hint", true) ?: true

    override fun onDisable(context: PluginContext) {
        context.logger.d("示例插件已停用")
    }

    override fun dispose() {
        context = null
    }

    companion object {
        const val ID = "sample"
        const val ROUTE = "sample"
    }
}

@Composable
fun SampleScreen(plugin: SamplePlugin) {
    val message by plugin.lastMessage.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(text = "示例插件", style = MaterialTheme.typography.headlineSmall)

        if (plugin.showHint()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "这个页面完全由插件提供：主题、导航、设置页都由内核统一管理。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(16.dp))
        SectionHeader("跨插件事件")
        CoreCard {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "在「待办」里新增或完成一条，这里会立刻收到事件。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(16.dp))
        SectionHeader("插件信息")
        CoreCard {
            Text(text = "id：${plugin.pluginId}", style = MaterialTheme.typography.bodyMedium)
            Text(text = "版本：${plugin.pluginVersion}", style = MaterialTheme.typography.bodyMedium)
            Text(text = "路由：${SamplePlugin.ROUTE}", style = MaterialTheme.typography.bodyMedium)
        }
    }
}
