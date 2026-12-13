plugins {
    alias(libs.plugins.android.application)
}

// Vera Mobile (ADR 0041) : sa propre version, même calcul du versionCode que Vera
val mobileVersionName = providers.gradleProperty("vera.mobile.versionName").get()
val mobileVersionCode = mobileVersionName.split(".").map(String::toInt).let { (major, minor, patch) ->
    (major * 10_000 + minor * 100 + patch).coerceAtLeast(1)
}

android {
    namespace = "com.fasosoft.vera.mobile"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.fasosoft.vera.mobile"
        minSdk = 26
        targetSdk = 34
        versionCode = mobileVersionCode
        versionName = mobileVersionName

        // Lot M4 : même identifiant OAuth Google que Vera (type « TV et appareils à saisie
        // limitée », portée drive.file), fourni par la CI ; vide en local : Drive « non configuré ».
        fun googleValue(name: String): String =
            (System.getenv(name) ?: providers.gradleProperty(name).orNull ?: "").replace("\"", "")
        buildConfigField("String", "GOOGLE_CLIENT_ID", "\"${googleValue("VERA_GOOGLE_CLIENT_ID")}\"")
        buildConfigField("String", "GOOGLE_CLIENT_SECRET", "\"${googleValue("VERA_GOOGLE_CLIENT_SECRET")}\"")
    }

    // Même clé de publication que Vera, fournie par la CI (apk-signe.yml)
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

    // Captures des écrans (Robolectric, graphismes natifs, Roborazzi), comme pour Vera
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("roborazzi.test.record", "true")
                it.systemProperty(
                    "roborazzi.record.filePathStrategy",
                    "relativePathFromRoborazziContextOutputDirectory",
                )
                it.maxHeapSize = "2g"
            }
        }
    }

    lint {
        abortOnError = true
        checkDependencies = true
        warningsAsErrors = false
        disable += "ChromeOsAbiSupport"
        // targetSdk 34 voulu, comme Vera : l'appli n'est pas publiée sur le Play Store
        disable += "OldTargetApi"
        disable += setOf("GradleDependency", "NewerVersionAvailable")
        // SecureRandom n'est faible que jusqu'à Android 4.3 ; minSdk 26
        disable += "TrulyRandom"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:sync"))
    // Lot M4 : connexion Google (GoogleAuth, GoogleDrive) et format des sauvegardes (BackupFormat)
    implementation(project(":core:support"))
    // Codes défaut expliqués en français (DtcCatalog), comme sur Vera
    implementation(project(":feature:obd"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.zxing.android.embedded)
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
}
