package com.github.daibiaochen6blip.dayform.processor

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSAnnotation
import com.google.devtools.ksp.symbol.KSClassDeclaration

private const val PLUGIN_ANNOTATION = "com.github.daibiaochen6blip.dayform.core.api.annotation.Plugin"
private const val GENERATED_PACKAGE = "com.github.daibiaochen6blip.dayform.generated"

class PluginProcessorProvider : SymbolProcessorProvider {
    override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor =
        PluginProcessor(environment.codeGenerator, environment.logger)
}

/**
 * 编译期插件发现：扫描本模块的 @Plugin 类，生成 PluginSupplier 实现。
 * 内核与 app 都不需要手写样板代码，也不需要运行时反射扫描。
 */
class PluginProcessor(
    private val codeGenerator: CodeGenerator,
    private val logger: KSPLogger,
) : SymbolProcessor {

    override fun process(resolver: Resolver): List<KSAnnotated> {
        val declarations = resolver.getSymbolsWithAnnotation(PLUGIN_ANNOTATION)
            .filterIsInstance<KSClassDeclaration>()
            .toList()

        if (declarations.isEmpty()) return emptyList()

        declarations.forEach { declaration ->
            val annotation = declaration.annotations
                .firstOrNull { it.shortName.asString() == "Plugin" }
            if (annotation == null) return@forEach

            val id = annotation.stringArgument("id")
            val version = annotation.stringArgument("version") ?: "1.0.0"

            if (id.isNullOrBlank()) {
                logger.error("@Plugin 缺少 id", declaration)
                return@forEach
            }
            generateSupplier(declaration, id, version)
        }
        return emptyList()
    }

    private fun generateSupplier(
        declaration: KSClassDeclaration,
        id: String,
        version: String,
    ) {
        val sourceClassName = declaration.simpleName.asString()
        val sourcePackage = declaration.packageName.asString()
        val supplierName = sourceClassName + "Supplier"
        val sourceFile = declaration.containingFile
        val dependencies =
            if (sourceFile != null) Dependencies(false, sourceFile) else Dependencies(false)

        val output = codeGenerator.createNewFile(dependencies, GENERATED_PACKAGE, supplierName)
        output.bufferedWriter().use { writer ->
            writer.write(
                """
                package $GENERATED_PACKAGE

                import com.github.daibiaochen6blip.dayform.core.api.plugin.Plugin
                import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginId
                import com.github.daibiaochen6blip.dayform.core.api.plugin.PluginSupplier

                public class $supplierName : PluginSupplier {
                    override val pluginId: PluginId = PluginId("$id")
                    override val declaredVersion: String = "$version"

                    override fun create(): Plugin = $sourcePackage.$sourceClassName()
                }
                """.trimIndent(),
            )
            writer.newLine()
        }
        logger.info("Dayform KSP 生成: $GENERATED_PACKAGE.$supplierName")
    }
}

private fun KSAnnotation.stringArgument(name: String): String? {
    val declared = arguments.firstOrNull { it.name?.asString() == name }?.value as? String
    if (declared != null) return declared
    return defaultArguments().firstOrNull { it.name?.asString() == name }?.value as? String
}
