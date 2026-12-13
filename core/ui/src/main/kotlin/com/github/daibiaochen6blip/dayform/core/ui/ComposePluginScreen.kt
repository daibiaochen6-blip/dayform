package com.github.daibiaochen6blip.dayform.core.ui

import androidx.compose.runtime.Composable
import com.github.daibiaochen6blip.dayform.core.api.nav.PluginScreen

/**
 * core:api 是纯 JVM 模块，无法引用 Composable；由本模块提供具体实现，
 * 内核渲染时把它当作可组合内容调用。
 */
class ComposePluginScreen(
    val content: @Composable () -> Unit,
) : PluginScreen
