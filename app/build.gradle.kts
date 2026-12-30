plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

android {
    androidResources { generateLocaleConfig = true }
    namespace = "com.kuzeai.galeriatelegram"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.kuzeai.galeriatelegram"
        minSdk = 26
        targetSdk = 36
        versionCode = 61
        versionName = "5.2.1"

        val apiId = System.getenv("TG_API_ID")?.trim()?.toIntOrNull() ?: 0
        val apiHash = System.getenv("TG_API_HASH")?.trim() ?: ""
        buildConfigField("int", "TG_API_ID", apiId.toString())
        buildConfigField("String", "TG_API_HASH", "\"$apiHash\"")
        ndk { abiFilters += "arm64-v8a" }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        getByName("debug") {
            isDebuggable = false
        }
    }

    lint {
        checkReleaseBuilds = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
}

dependencies {
    implementation(project(":widgets"))
    implementation(project(":ui"))
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation("com.google.dagger:hilt-android:2.61")
    ksp("com.google.dagger:hilt-compiler:2.61")
    ksp("org.jetbrains.kotlin:kotlin-metadata-jvm:2.5.0")
    implementation("androidx.compose.material3:material3:1.5.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    implementation("dev.g000sha256:tdl-coroutines:18.0.0")
    implementation("com.googlecode.libphonenumber:libphonenumber:8.13.50")
    implementation("com.google.android.gms:play-services-auth-api-phone:18.1.0")
    implementation("com.google.mlkit:image-labeling:17.0.9")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("androidx.media3:media3-transformer:1.10.1")
    implementation("androidx.media3:media3-effect:1.10.1")
    implementation("androidx.media3:media3-exoplayer:1.10.1")
    implementation("androidx.media3:media3-common:1.10.1")
    implementation("com.google.android.gms:play-services-cast-framework:21.5.0")
}

android {
    val ruta = System.getenv("KEYSTORE_PATH")
    if (ruta != null) {
        signingConfigs {
            create("fijo") {
                storeFile = file(ruta)
                storePassword = System.getenv("KEYSTORE_PASS")
                keyAlias = "galeria"
                keyPassword = System.getenv("KEYSTORE_PASS")
            }
        }
        buildTypes {
            getByName("debug") {
                signingConfig = signingConfigs.getByName("fijo")
            }
            getByName("release") {
                signingConfig = signingConfigs.getByName("fijo")
            }
        }
    }
}
