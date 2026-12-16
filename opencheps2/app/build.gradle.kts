plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "lv.opencheps.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "lv.opencheps.opencheps2"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "2.0.0-alpha01"
    }
    buildTypes {
        debug { applicationIdSuffix = ".debug" }
        release { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(project(":chess-core"))
    implementation(project(":vision"))
    implementation(project(":engine"))
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
}
