package com.github.daibiaochen6blip.dayform.core.kernel

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginId
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginState
import com.github.daibiaochen6blip.dayform.core.api.settings.SettingSpec
import com.github.daibiaochen6blip.dayform.core.ui.CoreCard
import com.github.daibiaochen6blip.dayform.core.ui.SectionHeader

/**
 * 内核统一设置页：插件只提交设置描述，渲染与存储都归内核。
 */
@Composable
fun SettingsScreen(
    engine: DayformEngine,
    infos: List<PluginInfo>,
    dark: Boolean,
    onDarkChange: (Boolean) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(text = "设置", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))

        CoreCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(text = "深色主题", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "立即生效，重启后保持",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = dark, onCheckedChange = onDarkChange)
            }
        }

        Spacer(Modifier.height(20.dp))
        SectionHeader("插件")
        infos.forEach { info ->
            PluginCard(engine = engine, info = info)
            Spacer(Modifier.height(10.dp))
        }

        Spacer(Modifier.height(24.dp))
        Text(
            text = "Dayform 1.0.0 · 内核 + 插件架构",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun PluginCard(engine: DayformEngine, info: PluginInfo) {
    CoreCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(text = info.name, style = MaterialTheme.typography.titleMedium)
                if (info.description.isNotBlank()) {
                    Text(
                        text = info.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "v${info.version} · ${stateLabel(info.state)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Switch(
                checked = info.enabled,
                onCheckedChange = { checked ->
                    if (checked) engine.enable(info.id) else engine.disable(info.id)
                },
            )
        }

        info.settings.forEach { spec ->
            when (spec) {
                is SettingSpec.Toggle -> ToggleSettingRow(engine, info.id, spec, info.enabled)
                is SettingSpec.Text -> TextSettingRow(spec)
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    engine: DayformEngine,
    pluginId: PluginId,
    spec: SettingSpec.Toggle,
    pluginEnabled: Boolean,
) {
    var value by remember(pluginId.value, spec.key, pluginEnabled) {
        mutableStateOf(engine.getBooleanSetting(pluginId, spec.key, spec.defaultValue))
    }
    val description = spec.description
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(text = spec.title, style = MaterialTheme.typography.bodyMedium)
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = value,
            enabled = pluginEnabled,
            onCheckedChange = { checked ->
                value = checked
                engine.putBooleanSetting(pluginId, spec.key, checked)
            },
        )
    }
}

@Composable
private fun TextSettingRow(spec: SettingSpec.Text) {
    Column(Modifier.padding(top = 12.dp)) {
        Text(text = spec.title, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = spec.defaultValue,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun stateLabel(state: PluginState): String = when (state) {
    PluginState.DISCOVERED -> "已发现"
    PluginState.REGISTERED -> "已注册"
    PluginState.INITIALIZED -> "已初始化"
    PluginState.ENABLED -> "运行中"
    PluginState.DISABLED -> "已停用"
    PluginState.ERROR -> "异常"
    PluginState.DISPOSED -> "已卸载"
}
