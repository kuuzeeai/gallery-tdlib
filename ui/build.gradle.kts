plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.fibelatti.ui"
    compileSdk = 37
    compileSdkMinor = 2
    defaultConfig { minSdk = 26 }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.core:core:1.20.0")
    implementation("androidx.compose.runtime:runtime:1.14.0-alpha03")
    implementation("androidx.compose.material3:material3:1.6.0-alpha03")
    implementation("androidx.compose.ui:ui:1.14.0-alpha03")
    implementation("androidx.compose.ui:ui-tooling-preview:1.14.0-alpha03")
}
