package com.github.daibiaochen6blip.dayform.core.api.plugin

/**
 * 插件状态机：
 * DISCOVERED -> REGISTERED -> INITIALIZED -> ENABLED <-> DISABLED -> DISPOSED，异常进入 ERROR。
 */
enum class PluginState {
    DISCOVERED,
    REGISTERED,
    INITIALIZED,
    ENABLED,
    DISABLED,
    ERROR,
    DISPOSED,
}

/** 启动优先级，仅在同一依赖层级内影响排序。 */
enum class PluginPriority {
    HIGH,
    NORMAL,
    LOW,
}
