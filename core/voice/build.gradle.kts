plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.fasosoft.vera.core.voice"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// AGP 9 compile le Kotlin lui-même : plus besoin du plugin kotlin-android
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.vosk.android)
}
