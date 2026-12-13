package com.github.daibiaochen6blip.dayform

import android.app.Application
import com.github.daibiaochen6blip.dayform.core.kernel.DayformEngine

/**
 * 壳应用：只负责创建内核并提交插件清单，不含任何业务逻辑。
 */
class DayformApplication : Application() {

    lateinit var engine: DayformEngine
        private set

    override fun onCreate() {
        super.onCreate()
        engine = DayformEngine(this)
        engine.boot(PluginCatalog.suppliers())
    }
}
