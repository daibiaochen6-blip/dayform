package com.github.daibiaochen6blip.dayform.core.api.settings

/**
 * 插件声明的一个设置项，由内核统一设置页渲染。
 */
sealed interface SettingSpec {
    val key: String
    val title: String
    val description: String?

    data class Toggle(
        override val key: String,
        override val title: String,
        override val description: String? = null,
        val defaultValue: Boolean = false,
    ) : SettingSpec

    data class Text(
        override val key: String,
        override val title: String,
        override val description: String? = null,
        val defaultValue: String = "",
    ) : SettingSpec
}

/** 插件注册设置项的通道。设置值按插件命名空间隔离存储。 */
interface SettingsRegistrar {
    fun toggle(
        key: String,
        title: String,
        description: String? = null,
        defaultValue: Boolean = false,
    )

    fun text(
        key: String,
        title: String,
        description: String? = null,
        defaultValue: String = "",
    )
}
