package com.github.daibiaochen6blip.dayform.core.api.annotation

/**
 * 编译期插件声明。KSP 处理器据此生成 PluginSupplier 实现。
 *
 * 注意：该注解与 [com.github.daibiaochen6blip.dayform.core.api.plugin.Plugin] 接口同名，
 * 因此放在独立的 annotation 包中，避免与接口冲突。
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
annotation class Plugin(
    val id: String,
    val name: String,
    val version: String,
    val description: String = "",
    val dependencies: Array<String> = [],
    val conflicts: Array<String> = [],
    val minKernelVersion: String = "1.0.0",
)
