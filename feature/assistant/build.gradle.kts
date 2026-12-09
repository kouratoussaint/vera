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
    api(project(":core:nlu"))
    implementation(project(":feature:greeting"))
    implementation(project(":feature:speed"))
    api(project(":feature:followup"))
    api(project(":feature:obd"))
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}

// Réponses de Vera : même exigence de couverture que les autres modules du domaine
kover {
    reports {
        verify {
            rule {
                minBound(70)
            }
        }
    }
}
