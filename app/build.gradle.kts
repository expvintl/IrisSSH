plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "dev.iris.ssh.app"
    compileSdk = 37
    compileSdkMinor = 1
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "dev.iris.ssh"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        ndk {
            // 仅保留真机用的 arm64-v8a，去掉 armeabi-v7a 与 x86 / x86_64 模拟器 ABI。
            abiFilters += "arm64-v8a"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = false
        disable += "UsingMaterialAndMaterial3Libraries"
    }

    androidResources {
        // 只保留应用支持的语言资源（英文、简体/繁体中文、德语、法语、日语、韩语、俄语），
        // 裁掉依赖库（appcompat、Material、Compose 等）自带的其它语言，减小 resources.arsc 与 res/ 体积。
        // 依赖库的英文/中文资源只存在带区域后缀的目录（en-rGB/en-rXX、zh-rCN/zh-rTW/zh-rHK，
        // 没有裸 values-en / values-zh），而 localeFilters 只匹配列出的具体 locale，所以需要把区域变体逐个列出。
        localeFilters.addAll(
            listOf(
                "en", "en-rAU", "en-rCA", "en-rGB", "en-rIN", "en-rXC",
                "zh", "zh-rCN", "zh-rHK", "zh-rTW",
                "de", "fr", "fr-rCA", "ja", "ko", "ru",
            ),
        )
    }

    signingConfigs {
        create("release") {
            val releaseKeystore = System.getenv("IRIS_RELEASE_KEYSTORE")
            if (!releaseKeystore.isNullOrBlank()) {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("IRIS_RELEASE_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("IRIS_RELEASE_KEY_ALIAS")
                keyPassword = System.getenv("IRIS_RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            // 发布签名：CI 通过环境变量提供 keystore；本地或未配置 secrets 时回退到 debug 签名，
            // 保证产出的 APK 可以直接安装验证。
            val releaseKeystore = System.getenv("IRIS_RELEASE_KEYSTORE")
            signingConfig = if (!releaseKeystore.isNullOrBlank()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }
}

ksp {
    // Room 导出 schema 的位置（原 core:database 模块的 schemas 目录已合并到 app/schemas）
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material)
    implementation(libs.androidx.compose.material.icons.core)

    implementation(libs.sqlcipher.android)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.sshlib)
    implementation(libs.termlib) {
        // termlib 的 POM 以 runtime 声明了 appcompat 与 Material Components (MDC)，
        // 但其代码与资源都没有引用它们；排除后整套 View 体系（appcompat/constraintlayout/
        // recyclerview/fragment/emoji2 等）不再进入 APK。termlib 自己只用到 Compose + material3。
        exclude(group = "com.google.android.material", module = "material")
        exclude(group = "androidx.appcompat", module = "appcompat")
        // 没有任何 @Preview 使用 ui-tooling-preview。
        exclude(group = "androidx.compose.ui", module = "ui-tooling-preview")
    }

    coreLibraryDesugaring(libs.desugar.jdk.libs)
    testImplementation(libs.junit)
}
