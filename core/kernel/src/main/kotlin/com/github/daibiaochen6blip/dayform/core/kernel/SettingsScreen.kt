package com.github.daibiaochen6blip.dayform.core.kernel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.github.daibiaochen6blip.dayform.core.api.appearance.ColorSource
import com.github.daibiaochen6blip.dayform.core.api.appearance.SurfaceStyle
import com.github.daibiaochen6blip.dayform.core.api.appearance.TabLabelMode
import com.github.daibiaochen6blip.dayform.core.api.appearance.ThemeMode
import com.github.daibiaochen6blip.dayform.core.api.nav.IconKeys
import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginState
import com.github.daibiaochen6blip.dayform.core.ui.DfFormPage
import com.github.daibiaochen6blip.dayform.core.ui.DfIconButton
import com.github.daibiaochen6blip.dayform.core.ui.DfNote
import com.github.daibiaochen6blip.dayform.core.ui.DfRow
import com.github.daibiaochen6blip.dayform.core.ui.DfSegmented
import com.github.daibiaochen6blip.dayform.core.ui.DfSwitchRow
import com.github.daibiaochen6blip.dayform.core.ui.dfSection
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.picker.MochiColorPickerSheet
import ui.feice.mochi.theme.MochiTheme

/** 预设主色：够用且互相区分，不做调色板玩具。 */
private val SeedColors = listOf(
    0xFF2E6B5E to "松绿",
    0xFF3A6EA5 to "雾蓝",
    0xFF7B5EA7 to "紫藤",
    0xFFB4635A to "陶土",
    0xFF8A6B3F to "麦金",
    0xFF4F7A5A to "苔绿",
    0xFF5C6470 to "青灰",
    0xFF9A4E63 to "梅红",
)

@Composable
fun SettingsScreen(engine: DayformEngine, onBack: () -> Unit) {
    val appearance by engine.appearance.config.collectAsState()
    val plugins by engine.pluginInfos.collectAsState()

    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    val pickerState = rememberMochiSheetState()

    DfFormPage(
        title = "设置",
        onBack = onBack,
    ) {
        item(key = "appearance") {
            ConfigSection(title = "外观") {
                DfSegmented(
                    items = ThemeMode.entries.map { it.label },
                    selectedIndex = ThemeMode.entries.indexOf(appearance.themeMode),
                    onSelect = { engine.setThemeMode(ThemeMode.entries[it]) },
                )
                Spacer(Modifier.height(10.dp))
                DfSegmented(
                    items = ColorSource.entries.map { it.label },
                    selectedIndex = ColorSource.entries.indexOf(appearance.colorSource),
                    onSelect = { engine.setColorSource(ColorSource.entries[it]) },
                )
            }
        }
        dfSection(key = "seed", footer = seedFootnote(appearance.colorSource)) {
            row(key = "seed-picker") {
                DfRow(
                    title = "主色",
                    subtitle = if (appearance.colorSource == ColorSource.CUSTOM) {
                        seedLabel(appearance.seedColor)
                    } else {
                        "选择「自定义颜色」后生效"
                    },
                    leadingKey = IconKeys.TARGET,
                    chevron = true,
                    onClick = { pickerOpen = true },
                )
            }
            if (appearance.colorSource == ColorSource.CUSTOM) {
                row(key = "seed-swatches") { SwatchRow(appearance.seedColor, engine::setSeedColor) }
            }
        }

        dfSection(
            key = "materials",
            header = "组件风格",
            footer = "液态玻璃按库的材质边界生效：栏、菜单、面板、弹窗和全部按钮一起换成玻璃，" +
                "切换后立即全局生效。分段控件、胶囊、开关这类嵌在列表里的控件和正文卡片保持实色，" +
                "玻璃不能取样包含它自己的内容，这是库的约定，和 iOS 26 一致。" +
                "Android 13 及以上是完整折射，12 是系统模糊，更低的系统退成半透明纯色。" +
                "玻璃会增加 GPU 与电量开销。",
        ) {
            row(key = "materials-choice") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    DfSegmented(
                        items = SurfaceStyle.entries.map { it.label },
                        selectedIndex = SurfaceStyle.entries.indexOf(appearance.surfaceStyle),
                        onSelect = { engine.setSurfaceStyle(SurfaceStyle.entries[it]) },
                    )
                }
            }
        }

        dfSection(key = "tabbar", header = "底栏") {
            row(key = "tabbar-labels") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    DfSegmented(
                        items = TabLabelMode.entries.map { it.label },
                        selectedIndex = TabLabelMode.entries.indexOf(appearance.tabLabelMode),
                        onSelect = { engine.setTabLabelMode(TabLabelMode.entries[it]) },
                    )
                }
            }
            row(key = "tabbar-hide") {
                DfSwitchRow(
                    title = "滑动时自动收起",
                    subtitle = "向下滚动内容时底栏让位，回到顶部再出现",
                    checked = appearance.tabAutoHide,
                    onCheckedChange = engine::setTabAutoHide,
                )
            }
        }

        // 只列出真正在跑的页面插件，不放"看起来能点、实际点不动"的开关。
        dfSection(
            key = "pages",
            header = "主页面",
            footer = "四个主页面是内置页面，始终启用。底栏形态在上面调整。",
        ) {
            plugins
                .filter { it.state == PluginState.ENABLED }
                .forEach { info ->
                    row(key = "page-${info.id.value}") {
                        DfRow(
                            title = info.name,
                            subtitle = info.description,
                            value = info.version,
                        )
                    }
                }
        }

        dfSection(key = "about", header = "关于") {
            row(key = "about-version") { DfRow(title = "版本", value = APP_VERSION) }
            row(key = "about-ui") { DfRow(title = "组件库", value = "mochi-compose 0.3.0") }
            row(key = "about-icons") { DfRow(title = "图标", value = "Fluent UI System Icons") }
        }

        item(key = "about-license") {
            DfNote("图标与组件库均为 MIT / Apache-2.0 许可，可自由分发。")
        }
    }

    ColorSheetHost(
        visible = pickerOpen,
        state = pickerState,
        color = Color(appearance.seedColor),
        onColorChange = { color -> engine.setSeedColor(color.toArgbLong()) },
        onDismiss = { pickerOpen = false },
    )
}

/** 分组小标题 + 一块控件。 */
@Composable
private fun ConfigSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = title,
            style = MochiTheme.textStyles.navTitle,
            color = MochiTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        content()
    }
}

/**
 * 颜色面板：内容常驻、由状态驱动。
 * 不可见时不要提前 return —— 面板的收起动画由库自己播，提前移出组合会直接消失。
 */
@Composable
private fun ColorSheetHost(
    visible: Boolean,
    state: MochiSheetState,
    color: Color,
    onColorChange: (Color) -> Unit,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(visible) {
        if (visible) state.show() else state.hide()
    }
    MochiColorPickerSheet(
        state = state,
        color = color,
        onColorChange = onColorChange,
        title = "自定义主色",
        onDismiss = {
            state.hide()
            onDismiss()
        },
    )
}

/** 8 个预设色块 + 名称。色块本身就是可点的圆，不是卡片。 */
@Composable
private fun SwatchRow(selected: Long, onPick: (Long) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SeedColors.forEach { (argb, name) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                DfIconButton(
                    key = if (selected == argb) IconKeys.CHECK_CIRCLE else IconKeys.CIRCLE,
                    contentDescription = name,
                    onClick = { onPick(argb) },
                    tint = Color(argb),
                    filled = selected == argb,
                )
                Text(
                    text = name,
                    style = MochiTheme.textStyles.footnote,
                    color = if (selected == argb) {
                        MochiTheme.colorScheme.primary
                    } else {
                        MochiTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

private fun seedLabel(argb: Long): String =
    SeedColors.firstOrNull { it.first == argb }?.second ?: "自定义"

private fun seedFootnote(source: ColorSource): String = when (source) {
    ColorSource.THEME -> "用主题自带的配色，不额外染色。"
    ColorSource.WALLPAPER -> "从系统壁纸取色（Android 12 及以上）。系统没有取色结果时用下面的主色。"
    ColorSource.CUSTOM -> "使用你选定的单一主色生成整套配色。"
}

private fun Color.toArgbLong(): Long = toArgb().toLong() and 0xFFFFFFFFL

/** 与 app 的 versionName 保持一致，避免两处数字打架 */
private const val APP_VERSION = "1.2.0"
