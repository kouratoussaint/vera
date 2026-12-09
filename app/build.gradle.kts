plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

val veraVersionName = providers.gradleProperty("vera.versionName").get()
val veraVersionCode = veraVersionName.split(".").map(String::toInt).let { (major, minor, patch) ->
    // Android exige un versionCode ≥ 1 : la version 0.0.0 prend donc 1
    (major * 10_000 + minor * 100 + patch).coerceAtLeast(1)
}

android {
    namespace = "com.fasosoft.vera"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.fasosoft.vera"
        // L'autoradio de référence tourne sous Android 8.1 (API 27)
        minSdk = 26
        targetSdk = 34
        versionCode = veraVersionCode
        versionName = veraVersionName
    }

    // Signature de publication : fournie par la CI via des variables d'environnement
    val keystorePath = System.getenv("VERA_KEYSTORE_PATH")
    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("VERA_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("VERA_KEY_ALIAS")
                keyPassword = System.getenv("VERA_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    lint {
        abortOnError = true
        checkDependencies = true
        warningsAsErrors = false
    }
}

dependencies {
    implementation(project(":core:nlu"))
    implementation(project(":core:voice"))
    implementation(project(":feature:greeting"))
    implementation(project(":feature:speed"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
}
