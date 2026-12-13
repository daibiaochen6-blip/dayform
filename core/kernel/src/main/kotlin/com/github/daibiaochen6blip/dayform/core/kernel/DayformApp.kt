package com.github.daibiaochen6blip.dayform.core.kernel

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.github.daibiaochen6blip.dayform.core.api.nav.NavigationEntry
import com.github.daibiaochen6blip.dayform.core.ui.ComposePluginScreen
import com.github.daibiaochen6blip.dayform.core.ui.DayformTheme
import com.github.daibiaochen6blip.dayform.core.ui.EmptyState

/**
 * 壳 UI：唯一的主题、唯一的 Scaffold、唯一的导航容器。
 * 插件只提交页面描述，渲染由内核统一完成。
 */
@Composable
fun DayformApp(engine: DayformEngine) {
    val dark by engine.uiState.dark.collectAsState()
    DayformTheme(darkTheme = dark) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            DayformShell(engine = engine, dark = dark)
        }
    }
}

@Composable
private fun DayformShell(engine: DayformEngine, dark: Boolean) {
    val entries by engine.navigation.entries.collectAsState()
    val infos by engine.pluginInfos.collectAsState()
    val currentRoute by engine.navigation.currentRoute.collectAsState()

    LaunchedEffect(entries, currentRoute) {
        val route = currentRoute
        val valid = route != null && (route == SETTINGS_ROUTE || entries.any { it.route == route })
        if (!valid) {
            engine.navigation.navigate(entries.firstOrNull()?.route ?: SETTINGS_ROUTE)
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                entries.forEach { entry ->
                    NavigationBarItem(
                        selected = currentRoute == entry.route,
                        onClick = { engine.navigation.navigate(entry.route) },
                        icon = { Text(text = entry.title.take(1)) },
                        label = { Text(text = entry.title) },
                    )
                }
                NavigationBarItem(
                    selected = currentRoute == SETTINGS_ROUTE,
                    onClick = { engine.navigation.navigate(SETTINGS_ROUTE) },
                    icon = { Text(text = "设") },
                    label = { Text(text = "设置") },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            ScreenContent(
                engine = engine,
                entries = entries,
                infos = infos,
                dark = dark,
                route = currentRoute,
            )
        }
    }
}

@Composable
private fun ScreenContent(
    engine: DayformEngine,
    entries: List<NavigationEntry>,
    infos: List<PluginInfo>,
    dark: Boolean,
    route: String?,
) {
    if (route == SETTINGS_ROUTE) {
        SettingsScreen(
            engine = engine,
            infos = infos,
            dark = dark,
            onDarkChange = engine::setDarkTheme,
        )
        return
    }

    val screen = entries.firstOrNull { it.route == route }?.screen
    if (screen is ComposePluginScreen) {
        screen.content()
    } else {
        EmptyState(
            title = "还没有可用页面",
            description = "到设置里启用一个插件",
        )
    }
}
