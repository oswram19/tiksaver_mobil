import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localPropertiesFile.inputStream().use { stream -> localProperties.load(stream) }
}

val versionPropsFile = rootProject.file("version.properties")
val versionProps = Properties()
if (versionPropsFile.exists()) {
    versionPropsFile.inputStream().use { stream -> versionProps.load(stream) }
}

var versionMajor = versionProps.getProperty("VERSION_MAJOR", "2").toIntOrNull() ?: 2
var versionMinor = versionProps.getProperty("VERSION_MINOR", "0").toIntOrNull() ?: 0
var appVersionCode = versionProps.getProperty("VERSION_CODE", "20").toIntOrNull() ?: 20
val lastBuildTime = versionProps.getProperty("LAST_BUILD_TIME", "0").toLongOrNull() ?: 0L

val isBuildingApk = gradle.startParameter.taskNames.any { taskName ->
    taskName.contains("assemble", ignoreCase = true) ||
        taskName.contains("bundle", ignoreCase = true) ||
        taskName.contains("install", ignoreCase = true)
}

val nowMs = System.currentTimeMillis()
if (isBuildingApk && (nowMs - lastBuildTime) > 60_000L) {
    versionMinor += 1
    if (versionMinor >= 10) {
        versionMajor += 1
        versionMinor = 0
    }
    appVersionCode += 1
    versionProps.setProperty("VERSION_MAJOR", versionMajor.toString())
    versionProps.setProperty("VERSION_MINOR", versionMinor.toString())
    versionProps.setProperty("VERSION_CODE", appVersionCode.toString())
    versionProps.setProperty("LAST_BUILD_TIME", nowMs.toString())
    versionPropsFile.outputStream().use { out ->
        versionProps.store(out, "Auto-incremented on APK build")
    }
}

val appVersionName = "$versionMajor.$versionMinor"
if (isBuildingApk) {
    println(">>> Compilando TikSaver APK versión: v$appVersionName (versionCode: $appVersionCode) -> tiksaver_mobil-v$appVersionName-*.apk")
}

android {
    namespace = "com.oswram.tiksaver_mobil"
    compileSdk = 35

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = "com.oswram.tiksaver_mobil"
        minSdk = 29
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName
        buildConfigField("String", "TIKSAVE_API_BASE_URL", "\"http://192.168.68.100:3000\"")
        buildConfigField("String", "RAPIDAPI_TIKTOK_URL", "\"https://tiktok-downloader27.p.rapidapi.com/tiktok\"")
        buildConfigField("String", "RAPIDAPI_TIKTOK_HOST", "\"tiktok-downloader27.p.rapidapi.com\"")
        buildConfigField("String", "RAPIDAPI_TIKTOK_KEY", "\"${localProperties.getProperty("rapidapi.tiktok.key", "")}\"")
        buildConfigField("String", "GITHUB_TOKEN", "\"${localProperties.getProperty("github.token", "")}\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            output.outputFileName.set("tiksaver_mobil-v$appVersionName-${variant.name}.apk")
        }
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.glide)
    implementation(libs.lifecycle.livedata)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.material)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
