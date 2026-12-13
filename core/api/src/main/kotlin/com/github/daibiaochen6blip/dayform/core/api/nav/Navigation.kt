package com.github.daibiaochen6blip.dayform.core.api.nav

/** 页面渲染描述。core:api 是纯 JVM 模块，因此这里只放标记接口，真正的 Composable 由 core:ui 提供。 */
interface PluginScreen

/** 图标 key，由内核统一映射，插件不直接依赖图标库。 */
data class IconSpec(val key: String)

/** 入口分组。 */
enum class NavGroup {
    PRIMARY,
    TOOLS,
    SYSTEM,
}

/** 入口出现的位置。 */
enum class EntryPoint {
    NAV_BAR,
    DRAWER,
}

/**
 * 一个可导航页面的完整描述，由插件提交给内核，内核持有唯一导航容器。
 */
data class NavigationEntry(
    val route: String,
    val title: String,
    val screen: PluginScreen,
    val icon: IconSpec = IconSpec("dot"),
    val group: NavGroup = NavGroup.TOOLS,
    val order: Int = 100,
    val entryPoint: EntryPoint = EntryPoint.NAV_BAR,
    val parentRoute: String? = null,
    /**
     * 固定入口：属于应用的四个主页面之一，不可在设置里停用。
     * 内核据此保证底栏始终是固定的四格，不会因为插件状态变化而增删。
     */
    val pinned: Boolean = false,
)

/** 插件注册导航入口的唯一通道。 */
interface NavigationRegistrar {
    fun page(entry: NavigationEntry)
    fun subPage(parentRoute: String, entry: NavigationEntry)
}
