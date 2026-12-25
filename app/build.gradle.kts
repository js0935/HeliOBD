plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

import java.util.Properties

val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

// 憑證不硬編碼於原始碼：由 gradle 屬性（-P）、local.properties（gitignored）或環境變數注入。
// 例：-Pheliobd.githubToken=ghp_xxx -Pheliobd.llmApiKey=nvapi-xxx
val localSecretProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun secretProperty(name: String, envName: String): String {
    val prop = (project.findProperty(name) as String?)?.trim().orEmpty()
    if (prop.isNotEmpty()) return prop
    val local = localSecretProperties.getProperty(name)?.trim().orEmpty()
    if (local.isNotEmpty()) return local
    return (System.getenv(envName) ?: "").trim()
}

fun kotlinStringLiteral(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

val embeddedGithubToken = secretProperty("heliobd.githubToken", "HELIOBD_GITHUB_TOKEN")
val embeddedLlmApiKey = secretProperty("heliobd.llmApiKey", "HELIOBD_LLM_API_KEY")

android {
    namespace = "com.heli.obd"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.heli.obd"
        minSdk = 26
        targetSdk = 36
        versionCode = 34
        versionName = "0.5.8"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "GITHUB_TOKEN", kotlinStringLiteral(embeddedGithubToken))
        buildConfigField("String", "LLM_API_KEY", kotlinStringLiteral(embeddedLlmApiKey))
    }

    buildFeatures {
        buildConfig = true
    }

    signingConfigs {
        create("release") {
            if (keystoreProperties.isNotEmpty()) {
                storeFile = rootProject.file("app/" + keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // 啟用 R8 壓縮/混淆 + 資源瘦身（APK 縮小約 40-60%）
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (keystoreProperties.isNotEmpty()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.material)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)

    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
}
