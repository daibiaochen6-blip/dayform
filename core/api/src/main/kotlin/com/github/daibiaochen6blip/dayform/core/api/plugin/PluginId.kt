package com.github.daibiaochen6blip.dayform.core.api.plugin

/**
 * 插件唯一标识。全局唯一，小写字母开头，只允许小写字母、数字与下划线。
 */
data class PluginId(val value: String) {

    init {
        require(VALUE_PATTERN.matches(value)) { "非法的插件 id: $value" }
    }

    override fun toString(): String = value

    private companion object {
        val VALUE_PATTERN = Regex("[a-z][a-z0-9_]*")
    }
}
