import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// ---------------------------------------------------------------- 签名配置
// 从项目根目录的 keystore.properties 读取签名凭据。
// 该文件不纳入版本控制；若缺失（如 CI 环境），release 将产出未签名 APK。
val keystoreProps = Properties()
run {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { keystoreProps.load(it) }
}
val hasSigningConfig = keystoreProps.getProperty("storeFile") != null &&
    rootProject.file(keystoreProps.getProperty("storeFile")).exists()

android {
    namespace = "net.laohuangmc.aiapi"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "net.laohuangmc.aiapi"
        minSdk = 24
        targetSdk = 37
        versionCode = 7
        versionName = "2.0"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (hasSigningConfig) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // 性能取舍说明：
            // 1) debuggable=true 会让 ART 进入 DEBUG_ALWAYS_JIT（禁用 AOT 预编译），
            //    在 MT6765 这类低端芯片上冷启动会慢 2~3 倍。
            // 2) 因此 debug 包也关闭 debuggable，让 ART 正常做 AOT 编译。
            // 3) 代价：无法挂断点调试。需要断点调试时临时把下面改为 true。
            // 4) 开启 R8 裁剪 + 优化，但保留类名（规则见 keepRules）。
            isDebuggable = false
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
            if (hasSigningConfig) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/*.kotlin_module"
            excludes += "/DebugProbesKt.bin"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.startup.runtime)
    implementation(libs.androidx.appcompat.core)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.okhttp)
    implementation(libs.okhttp.sse)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    // 工作区（SAF 文件读写）
    implementation(libs.androidx.documentfile)
    // 网页正文提取（HTML 附件 + FetchUrl 工具共用）
    implementation(libs.jsoup)
    // Shizuku shell 能力
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    debugImplementation(libs.androidx.compose.ui.tooling)
}
