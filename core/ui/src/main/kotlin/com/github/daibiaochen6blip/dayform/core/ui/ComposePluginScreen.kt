package com.github.daibiaochen6blip.dayform.core.ui

import androidx.compose.runtime.Composable
import com.github.daibiaochen6blip.dayform.core.api.nav.PluginScreen

/**
 * 底栏某一页内部的导航能力。
 *
 * 编辑表单是整页（push 一条路由），不是底部面板：面板里再弹日期选择器、
 * 下面还压着键盘，是桌面对话框硬塞进手机的做法。
 */
interface TabNav {
    /** 当前渲染的路由 */
    val route: String

    fun push(route: String)

    fun pop()

    /** 用一条新路由替换当前页（保存后回到列表） */
    fun replace(route: String)
}

/**
 * core:api 是纯 JVM 模块，无法引用 Composable；由本模块提供具体实现。
 * 内核把当前路由和导航能力交给插件，插件自己决定渲染根页还是某个编辑页。
 */
class ComposePluginScreen(
    val content: @Composable (nav: TabNav, route: String) -> Unit,
) : PluginScreen
