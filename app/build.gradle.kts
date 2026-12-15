import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "cn.prologuez.simpleaccounting"
    compileSdk = 36

    defaultConfig {
        applicationId = "cn.prologuez.simpleaccounting"
        minSdk = 26
        targetSdk = 36
        versionCode = 10
        versionName = "0.6.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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

    sourceSets {
        // 迁移测试要用 app/schemas 里的历史 schema 建旧库，必须打进 androidTest 的 assets
        getByName("androidTest").assets.srcDir("$projectDir/schemas")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

ksp {
    // 导出 Room schema，便于以后写迁移与迁移测试
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    // JVM 单测里 viewModelScope 需要一个 Main dispatcher（生产由 Android 运行时提供）
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    // 迁移测试（v1 -> v2）用 MigrationTestHelper
    androidTestImplementation(libs.androidx.room.testing)

    constraints {
        // Room 2.8.5 的迁移库用 kotlinx-serialization 1.8.1 编译，而 androidx 的传递依赖把它压到 1.7.3，
        // 读 schema 时会抛 AbstractMethodError（GeneratedSerializer 接口在 1.8 有变化）。
        // androidTest 与主工程共用同一套解析结果（consistent resolution），所以在这里统一抬高版本。
        implementation(libs.kotlinx.serialization.core)
        implementation(libs.kotlinx.serialization.json)
    }
}

// 迁移测试必须打包本轮 KSP 导出的结构，避免并行构建读到上次的 schema。
tasks.matching { it.name == "mergeDebugAndroidTestAssets" }.configureEach {
    dependsOn("kspDebugKotlin")
}
