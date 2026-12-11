plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.android.lint)
    alias(libs.plugins.kover)
    // v0.46 : lecture des versions publiées sur GitHub
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// SecureRandom n'est faible que jusqu'à Android 4.3 ; Vera demande Android 8 (API 26)
lint {
    disable += "TrulyRandom"
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}

// Journal et mises à jour : même exigence de couverture que les autres modules
kover {
    reports {
        verify {
            rule {
                minBound(70)
            }
        }
    }
}
