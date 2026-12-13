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
import com.github.daibiaochen6blip.dayform.core.api.nav.NavGroup
import com.github.daibiaochen6blip.dayform.core.api.nav.NavigationEntry
import com.github.daibiaochen6blip.dayform.core.ui.ComposePluginScreen
import com.github.daibiaochen6blip.dayform.core.ui.DayformTheme
import com.github.daibiaochen6blip.dayform.core.ui.DfIcon
import com.github.daibiaochen6blip.dayform.core.ui.DfPlaceholder
import com.github.daibiaochen6blip.dayform.core.ui.LocalSettingsAction
import com.github.daibiaochen6blip.dayform.core.ui.TabNav
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.navigation.rememberMochiTabScaffoldState

/** 根路由：底栏四页所在的那一屏。 */
private const val ROOT_ROUTE = "__root"

/** 底栏固定四格。少了或多了都是装配错误，不做静默截断。 */
private const val REQUIRED_TABS = 4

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
    }

    if (tabs.size != REQUIRED_TABS) {
        // 底栏四格是产品约定。数量对不上就如实说明，不要把第五个页面悄悄丢掉，
        // 也不要拿"请查看日志"打发用户。
        DfPlaceholder(
            title = "主页面没有加载完整",
            message = "需要四个主页面，当前只加载到 ${tabs.size} 个。重新加载通常可以恢复，你的数据不会丢。",
            actionLabel = "重新加载",
            onAction = { engine.retryBoot() },
        )
        return
    }

    val state = rememberMochiTabScaffoldState()

    val items = remember(tabs) {
        persistentListOf(
            *tabs.map { entry ->
                MochiTabItem(
                    label = entry.title,
                    icon = { tint -> DfIcon(key = entry.icon.key, tint = tint, size = 24.dp) },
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
        val entry = tabs.getOrNull(index)
        if (entry == null) {
            DfPlaceholder(
                title = "这一页没有加载",
                message = "切到其他页再回来通常可以恢复。",
            )
            return@MochiTabScaffold
        }
        TabHost(entry = entry, onOpenSettings = onOpenSettings)
    }
}

/**
 * 单个底栏页：自己的一条导航栈，列表 → 编辑页是整页侧推。
 * 每页各有一条栈，切页时各自的编辑状态不会互相覆盖。
 */
@Composable
private fun TabHost(entry: NavigationEntry, onOpenSettings: () -> Unit) {
    val screen = entry.screen as? ComposePluginScreen
    if (screen == null) {
        DfPlaceholder(
            title = "${entry.title}这一页暂时打不开",
            message = "它所属的模块没有加载成功，重新打开应用通常可以恢复。",
        )
        return
    }

    val navigator = rememberMochiNavigator(entry.route)

    CompositionLocalProvider(LocalSettingsAction provides onOpenSettings) {
        MochiNavHost(navigator, Modifier.fillMaxSize()) { route ->
            screen.content(TabNavigator(navigator, route), route)
        }
    }
}

/** 把 mochi 的导航器适配成插件能用的最小接口。 */
private class TabNavigator(
    private val navigator: MochiNavigator,
    override val route: String,
) : TabNav {

    override fun push(route: String) {
        navigator.push(route)
    }

    override fun pop() {
        if (navigator.canPop) navigator.pop()
    }

    override fun replace(route: String) {
        if (navigator.canPop) {
            navigator.pop()
        } else {
            navigator.push(route)
        }
    }
}
