plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.parcelize")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

android {
    namespace = "com.fibelatti.photowidget"
    compileSdk = 37
    compileSdkMinor = 2
    defaultConfig {
        minSdk = 26
        buildConfigField("String", "VERSION_NAME", "\"1.51.2\"")
        resValue("string", "app_name", "Gallery")
    }
    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
        viewBinding = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
            "-opt-in=kotlin.ExperimentalStdlibApi",
        )
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

dependencies {
    implementation(project(":ui"))
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.9.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("com.google.android.material:material:1.14.0")
    implementation("androidx.graphics:graphics-shapes:1.1.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.palette:palette-ktx:1.1.0")
    implementation("androidx.work:work-runtime:2.12.0")
    implementation("androidx.navigation3:navigation3-runtime:1.2.2")
    implementation("androidx.navigation3:navigation3-ui:1.2.2")
    implementation("androidx.compose.runtime:runtime:1.14.0-alpha03")
    implementation("androidx.compose.material3:material3:1.6.0-alpha03")
    implementation("androidx.compose.ui:ui:1.14.0-alpha03")
    implementation("androidx.compose.ui:ui-tooling-preview:1.14.0-alpha03")
    implementation("androidx.compose.material3.adaptive:adaptive-android:1.3.0")
    ksp("org.jetbrains.kotlin:kotlin-metadata-jvm:2.5.0")
    ksp("com.google.dagger:hilt-compiler:2.61")
    ksp("androidx.hilt:hilt-compiler:1.4.0")
    implementation("com.google.dagger:hilt-android:2.61")
    implementation("androidx.hilt:hilt-lifecycle-viewmodel-compose:1.4.0")
    implementation("androidx.hilt:hilt-work:1.4.0")
    implementation("androidx.room:room-runtime:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    implementation("com.vanniktech:android-image-cropper:4.7.0")
    implementation("io.coil-kt.coil3:coil:3.7.0")
    implementation("pl.droidsonroids.gif:android-gif-drawable:1.2.34")
    implementation("sh.calvin.reorderable:reorderable:3.1.0")
    implementation("com.github.skydoves:colorpicker-compose:1.3.0")
    implementation("net.engawapg.lib:zoomable:2.17.0")
    implementation("com.mikepenz:aboutlibraries-compose-m3:15.3.0")
    implementation("com.jakewharton.timber:timber:5.0.1")
}
