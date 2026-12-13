package com.github.daibiaochen6blip.dayform.core.api.annotation

/**
 * 编译期插件声明：给插件类一份自描述，便于检索与文档生成。
 * 激活仍由 app 的 PluginCatalog 显式登记 PluginSupplier 完成。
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
