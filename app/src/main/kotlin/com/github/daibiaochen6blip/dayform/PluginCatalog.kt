package com.github.daibiaochen6blip.dayform

import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginSupplier
import com.github.daibiaochen6blip.dayform.generated.SamplePluginSupplier
import com.github.daibiaochen6blip.dayform.generated.TodoPluginSupplier

/**
 * 编译期插件清单。
 *
 * 新增插件的完整步骤：
 * 1. settings.gradle.kts 里 include 新模块；
 * 2. app/build.gradle.kts 里加 implementation(project(":plugins:xxx"))；
 * 3. 下面 listOf 里加一条 —— supplier 由 KSP 自动生成，不需要手写。
 *
 * 内核代码零改动。
 */
object PluginCatalog {

    fun suppliers(): List<PluginSupplier> = listOf(
        TodoPluginSupplier(),
        SamplePluginSupplier(),
    )
}
