plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.lint)
    alias(libs.plugins.kover)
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

dependencies {
    // v0.70 : les données copiées sur le téléphone sont des éléments JSON (API publique)
    api(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}

// Liaison avec Vera Mobile (M0) : même exigence de couverture que les autres modules
kover {
    reports {
        verify {
            rule {
                minBound(70)
            }
        }
    }
}
