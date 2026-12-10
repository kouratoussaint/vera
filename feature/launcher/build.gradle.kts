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
    implementation(libs.kotlinx.serialization.json)
    implementation(project(":core:nlu"))
    testImplementation(libs.junit)
}

// Lanceur (ADR 0014) : même exigence de couverture que les autres modules du domaine
kover {
    reports {
        verify {
            rule {
                minBound(70)
            }
        }
    }
}
