plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.github.daibiaochen6blip.dayform"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.github.daibiaochen6blip.dayform"
        minSdk = 24
        targetSdk = 36
        versionCode = 3
        // 与 SettingsScreen 的 APP_VERSION 保持一致，避免两处数字打架
        versionName = "1.2.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:api"))
    implementation(project(":core:kernel"))
    implementation(project(":core:ui"))

    // 四个主页面各是一个插件；内核代码零改动，入口顺序由插件自己声明
    implementation(project(":plugins:tasks"))
    implementation(project(":plugins:calendar"))
    implementation(project(":plugins:growth"))
    implementation(project(":plugins:journal"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    debugImplementation(libs.compose.ui.tooling)
}
