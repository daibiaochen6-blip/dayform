package com.github.daibiaochen6blip.dayform.core.kernel

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.github.daibiaochen6blip.dayform.core.ui.DfBadge
import com.github.daibiaochen6blip.dayform.core.ui.DfCard
import com.github.daibiaochen6blip.dayform.core.ui.DfDivider
import com.github.daibiaochen6blip.dayform.core.ui.DfIcon
import com.github.daibiaochen6blip.dayform.core.ui.DfRow
import com.github.daibiaochen6blip.dayform.core.ui.DfSection
import com.github.daibiaochen6blip.dayform.core.ui.DfSegmented
import com.github.daibiaochen6blip.dayform.core.ui.DfSwitchRow
import com.github.daibiaochen6blip.dayform.core.ui.DfTextButton
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.picker.MochiColorPickerSheet
import ui.feice.mochi.theme.MochiTheme

/** 预设色板：够用且不喧宾夺主。 */
private val PresetColors: List<Long> = listOf(
    0xFF2E6B5E, 0xFF1F5F8B, 0xFF6B4E9B, 0xFF9B4E6B,
    0xFFB4552D, 0xFF2D7B4F, 0xFF4A4A55, 0xFF8B6A1F,
)

/**
 * 设置页：内核自己的次级页面，不属于任何插件。
 * 外观三项（明暗 / 取色 / 组件风格）与底栏形态都在这里改，改完立即全局生效。
 */
@Composable
fun SettingsScreen(
    engine: DayformEngine,
    onBack: () -> Unit,
) {
    val appearance by engine.appearance.config.collectAsState()
    val infos by engine.pluginInfos.collectAsState()

    var pickerOpen by remember { mutableStateOf(false) }
    val pickerState = rememberMochiSheetState()

    MochiCompactTitleScaffold(
        title = "设置",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        // ---------------- 外观 ----------------
        DfSection(title = "外观") {
            DfCard {
                DfRow(
                    title = "明暗模式",
                    subtitle = "跟随系统时会随系统深浅色自动切换",
                )
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    DfSegmented(
                        items = ThemeMode.entries.map { it.label },
                        selectedIndex = ThemeMode.entries.indexOf(appearance.themeMode),
                        onSelect = { engine.setThemeMode(ThemeMode.entries[it]) },
                    )
                }
                Spacer(Modifier.height(14.dp))
                DfDivider(startInset = 16.dp)
                DfRow(
                    title = "主色来源",
                    subtitle = "跟随壁纸取色在 Android 12 及以上由系统从壁纸取主色",
                )
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    DfSegmented(
                        items = ColorSource.entries.map { it.label },
                        selectedIndex = ColorSource.entries.indexOf(appearance.colorSource),
                        onSelect = { engine.setColorSource(ColorSource.entries[it]) },
                    )
                }
                Spacer(Modifier.height(14.dp))
                DfDivider(startInset = 16.dp)
                DfRow(
                    title = "自定义颜色",
                    subtitle = if (appearance.colorSource == ColorSource.CUSTOM) "当前在用自定义主色" else "点色块或自定义可切换",
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PresetColors.forEach { argb ->
                        val selected = appearance.colorSource == ColorSource.CUSTOM &&
                            appearance.seedColor == argb
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(Color(argb), MochiTheme.shapes.full)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) {
                                        MochiTheme.colorScheme.onSurface
                                    } else {
                                        MochiTheme.colorScheme.outlineVariant
                                    },
                                    shape = MochiTheme.shapes.full,
                                )
                                .clickable { engine.setSeedColor(argb) },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    DfTextButton(text = "自定义", onClick = { pickerOpen = true })
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        Spacer(Modifier.height(20.dp))

        // ---------------- 组件风格 ----------------
        DfSection(title = "组件风格") {
            DfCard {
                DfRow(
                    title = "视觉风格",
                    subtitle = "切换后全局生效：底栏、顶栏、面板、弹窗与正文卡片一起变",
                )
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    DfSegmented(
                        items = SurfaceStyle.entries.map { it.label },
                        selectedIndex = SurfaceStyle.entries.indexOf(appearance.surfaceStyle),
                        onSelect = { engine.setSurfaceStyle(SurfaceStyle.entries[it]) },
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (appearance.surfaceStyle == SurfaceStyle.LIQUID_GLASS) {
                        "液态玻璃靠实时折射背后的内容取景，Android 13 及以上是完整效果，12 是系统模糊，更低版本退成半透明纯色；耗电也会高一些。"
                    } else {
                        "麻薯风格是实心卡片加投影，最省电，任何机型都一致。"
                    },
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(12.dp))
            }
        }

        Spacer(Modifier.height(20.dp))

        // ---------------- 底栏 ----------------
        DfSection(title = "底栏") {
            DfCard {
                DfRow(title = "显示方式", subtitle = "仅图标更紧凑，图标与文字更好认")
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    DfSegmented(
                        items = TabLabelMode.entries.map { it.label },
                        selectedIndex = TabLabelMode.entries.indexOf(appearance.tabLabelMode),
                        onSelect = { engine.setTabLabelMode(TabLabelMode.entries[it]) },
                    )
                }
                Spacer(Modifier.height(10.dp))
                DfDivider(startInset = 16.dp)
                DfSwitchRow(
                    title = "下滑自动收起",
                    description = "向下滚动时收成当前页的圆形图标，向上滚或点一下展开",
                    checked = appearance.tabAutoHide,
                    onCheckedChange = { engine.setTabAutoHide(it) },
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        // ---------------- 页面插件 ----------------
        DfSection(title = "页面插件") {
            DfCard {
                if (infos.isEmpty()) {
                    Text(
                        text = "插件尚未加载完成",
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                infos.forEachIndexed { index, info ->
                    if (index > 0) DfDivider(startInset = 16.dp)
                    DfRow(
                        title = info.name,
                        subtitle = info.description,
                        value = "v${info.version}",
                        trailing = {
                            DfBadge(
                                text = if (info.enabled) "已启用" else "未启用",
                                color = if (info.enabled) {
                                    MochiTheme.colorScheme.primary
                                } else {
                                    MochiTheme.colorScheme.error
                                },
                            )
                        },
                    )
                }
            }
            Text(
                text = "四个主页面是内置插件，为保证底栏固定四格不可在此停用；插件自身的设置项随插件声明自动出现在这里。",
                style = MochiTheme.textStyles.footnote,
                color = MochiTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            )
        }

        Spacer(Modifier.height(20.dp))

        // ---------------- 关于 ----------------
        DfSection(title = "关于") {
            DfCard {
                DfRow(title = "Dayform", subtitle = "内核 + 编译期插件系统", value = "1.1.0")
                DfDivider(startInset = 16.dp)
                DfRow(title = "UI 组件库", subtitle = "mochi-compose 0.3.0（Apache-2.0）")
                DfDivider(startInset = 16.dp)
                DfRow(title = "图标", subtitle = "Microsoft Fluent UI System Icons（MIT）")
            }
        }

        Spacer(Modifier.height(40.dp))
    }

    // 取色面板常驻组合，开关交给 sheet 状态，收起动画才播得完
    LaunchedEffect(pickerOpen) {
        if (pickerOpen) pickerState.show() else pickerState.hide()
    }
    MochiColorPickerSheet(
        state = pickerState,
        color = Color(appearance.seedColor),
        onColorChange = { color ->
            engine.setSeedColor(color.toArgb().toLong() and 0xFFFFFFFFL)
        },
        title = "自定义主色",
        onDismiss = { pickerOpen = false },
    )
}
