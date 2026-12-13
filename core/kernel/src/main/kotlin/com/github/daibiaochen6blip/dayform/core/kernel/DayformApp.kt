package com.github.daibiaochen6blip.dayform.core.kernel

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.daibiaochen6blip.dayform.core.api.appearance.AppearanceConfig
import com.github.daibiaochen6blip.dayform.core.api.appearance.TabLabelMode
import com.github.daibiaochen6blip.dayform.core.api.nav.EntryPoint
import com.github.daibiaochen6blip.dayform.core.api.nav.IconKeys
import com.github.daibiaochen6blip.dayform.core.api.nav.NavGroup
import com.github.daibiaochen6blip.dayform.core.api.nav.NavigationEntry
import com.github.daibiaochen6blip.dayform.core.ui.ComposePluginScreen
import com.github.daibiaochen6blip.dayform.core.ui.DfIcon
import com.github.daibiaochen6blip.dayform.core.ui.DfPlaceholder
import com.github.daibiaochen6blip.dayform.core.ui.DayformTheme
import com.github.daibiaochen6blip.dayform.core.ui.LocalSettingsAction
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.navigation.rememberMochiTabScaffoldState

/** 根路由：底栏四页所在的那一屏。 */
private const val ROOT_ROUTE = "__root"

/** 底栏固定四格，顺序由插件声明的 order 决定。 */
private const val MAX_TABS = 4

/**
 * 壳 UI：唯一的主题、唯一的导航容器、唯一的底栏。
 * 插件只提交页面描述，渲染与外观由内核统一完成。
 */
@Composable
fun DayformApp(engine: DayformEngine) {
    val appearance by engine.appearance.config.collectAsState()

    DayformTheme(appearance = appearance) {
        ProvideMochiOverscroll {
            val navigator = rememberMochiNavigator(ROOT_ROUTE)
            MochiNavHost(navigator, Modifier.fillMaxSize()) { route ->
                if (route == SETTINGS_ROUTE) {
                    SettingsScreen(
                        engine = engine,
                        onBack = { navigator.pop() },
                    )
                } else {
                    RootTabs(
                        engine = engine,
                        appearance = appearance,
                        onOpenSettings = { navigator.push(SETTINGS_ROUTE) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RootTabs(
    engine: DayformEngine,
    appearance: AppearanceConfig,
    onOpenSettings: () -> Unit,
) {
    val entries by engine.navigation.entries.collectAsState()

    val tabs: List<NavigationEntry> = remember(entries) {
        entries
            .filter { it.group == NavGroup.PRIMARY && it.entryPoint == EntryPoint.NAV_BAR }
            .sortedBy { it.order }
            .take(MAX_TABS)
    }

    val state = rememberMochiTabScaffoldState()

    // 插件被停用后入口会变少，把选中项收敛回合法范围，避免索引越界
    LaunchedEffect(tabs.size) {
        if (tabs.isNotEmpty() && state.selectedIndex > tabs.lastIndex) {
            state.select(tabs.lastIndex)
        }
    }

    if (tabs.isEmpty()) {
        DfPlaceholder(
            title = "没有可用页面",
            message = "四个主页面插件都没能启动，请查看日志后重启应用",
        )
        return
    }

    val items = remember(tabs) {
        persistentListOf(
            *tabs.map { entry ->
                MochiTabItem(
                    label = entry.title,
                    icon = { tint ->
                        DfIcon(key = entry.icon.key, tint = tint, size = 24.dp)
                    },
                    selectedIcon = { tint ->
                        DfIcon(key = entry.icon.key, tint = tint, size = 24.dp, filled = true)
                    },
                )
            }.toTypedArray(),
        )
    }

    val behavior = if (appearance.tabLabelMode == TabLabelMode.ICON_ONLY) {
        MochiTabBarDefaults.iconOnlyBehavior()
    } else {
        MochiTabBarDefaults.behavior(showLabels = true)
    }

    MochiTabScaffold(
        items = items,
        state = state,
        behavior = behavior,
        swipeBetweenTabs = true,
        collapseOnScroll = appearance.tabAutoHide,
    ) { index ->
        val inlined = tabs.getOrNull(index)
        val screen = inlined?.screen
        CompositionLocalProvider(LocalSettingsAction provides onOpenSettings) {
            if (screen is ComposePluginScreen) {
                screen.content()
            } else {
                DfPlaceholder(
                    title = inlined?.title ?: "页面未就绪",
                    message = "该页面所属插件当前未启用，可在设置里重新启用",
                )
            }
        }
    }
}
