plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.detekt)
}

import java.util.Properties

val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

// ??銝′蝺函Ⅳ?澆?憪Ⅳ嚗 gradle 撅祆改?-P嚗ocal.properties嚗itignored嚗??啣?霈瘜典??
// 靘?-Pheliobd.githubToken=ghp_xxx -Pheliobd.llmApiKey=nvapi-xxx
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
        versionCode = 43
        versionName = "0.7.1"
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
            // ? R8 憯葬/瘛瑟? + 鞈??西澈嚗PK 蝮桀?蝝?40-60%嚗?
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
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("com.google.android.gms:play-services-wearable:19.0.0")

    testImplementation(libs.junit)
    testImplementation(libs.org.json)

    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
}

// ===== detekt 靜態分析（基線：config/detekt/baseline.xml，只擋新違規） =====
detekt {
    buildUponDefaultConfig = true
    allRules = false
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
    baseline = file("$rootDir/config/detekt/baseline.xml")
    source.setFrom(files("src/main/java", "src/test/java", "src/androidTest/java"))
    parallel = true
}
tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach {
    jvmTarget = "17"
    reports {
        html.required.set(true)
        xml.required.set(false)
        txt.required.set(false)
        sarif.required.set(false)
        md.required.set(false)
    }
}
tasks.withType<io.gitlab.arturbosch.detekt.DetektCreateBaselineTask>().configureEach {
    jvmTarget = "17"
}
