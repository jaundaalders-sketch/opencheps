plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "lv.opencheps.vision"
    compileSdk = 35
    defaultConfig { minSdk = 26 }
}
kotlin { jvmToolchain(17) }

dependencies {
    implementation(project(":chess-core"))
}
