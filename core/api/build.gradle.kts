plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // 跨插件视图用 StateFlow 广播数据变化；这是纯 JVM 库，不影响 core:api 的纯 JVM 约束
    api(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
}
