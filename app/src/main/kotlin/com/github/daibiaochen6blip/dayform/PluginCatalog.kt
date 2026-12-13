package com.github.daibiaochen6blip.dayform

import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginSupplier
import com.github.daibiaochen6blip.dayform.plugin.calendar.CalendarPluginSupplier
import com.github.daibiaochen6blip.dayform.plugin.growth.GrowthPluginSupplier
import com.github.daibiaochen6blip.dayform.plugin.journal.JournalPluginSupplier
import com.github.daibiaochen6blip.dayform.plugin.tasks.TasksPluginSupplier

/**
 * 插件清单。新增插件的完整步骤：
 * 1. settings.gradle.kts 里 include 新模块；
 * 2. app/build.gradle.kts 里加 implementation(project(":plugins:xxx"))；
 * 3. 下面 listOf 里加一条。
 *
 * 内核代码零改动。四个主页面插件用 `order` 声明底栏顺序，内核按序取前四个固定入口。
 */
object PluginCatalog {

    fun suppliers(): List<PluginSupplier> = listOf(
        TasksPluginSupplier(),
        CalendarPluginSupplier(),
        GrowthPluginSupplier(),
        JournalPluginSupplier(),
    )
}
