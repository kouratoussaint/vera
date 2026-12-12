import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.util.zip.ZipInputStream

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
}

val veraVersionName = providers.gradleProperty("vera.versionName").get()
val veraVersionCode = veraVersionName.split(".").map(String::toInt).let { (major, minor, patch) ->
    // Android exige un versionCode ≥ 1 : la version 0.0.0 prend donc 1
    (major * 10_000 + minor * 100 + patch).coerceAtLeast(1)
}

android {
    namespace = "com.fasosoft.vera"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.fasosoft.vera"
        // L'autoradio de référence tourne sous Android 8.1 (API 27)
        minSdk = 26
        targetSdk = 34
        versionCode = veraVersionCode
        versionName = veraVersionName

        // Autoradios et téléphones ARM uniquement (cahier des charges) : APK plus léger
        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a")
        }

        // v0.47 : identifiant OAuth Google (type « TV et appareils à saisie limitée ») pour la
        // sauvegarde Google Drive, fourni par la CI (secrets VERA_GOOGLE_CLIENT_ID et
        // VERA_GOOGLE_CLIENT_SECRET) ; vide en local : Drive s'affiche alors « non configuré ».
        fun googleValue(name: String): String =
            (System.getenv(name) ?: providers.gradleProperty(name).orNull ?: "").replace("\"", "")
        buildConfigField("String", "GOOGLE_CLIENT_ID", "\"${googleValue("VERA_GOOGLE_CLIENT_ID")}\"")
        buildConfigField("String", "GOOGLE_CLIENT_SECRET", "\"${googleValue("VERA_GOOGLE_CLIENT_SECRET")}\"")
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

    // Les tests de capture d'écran lisent les vraies ressources (thèmes, polices, mises en page)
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
        // Appli pour autoradios et téléphones ARM : pas de Chromebook x86 visé
        disable += "ChromeOsAbiSupport"
        // targetSdk 34 voulu : l'autoradio est en Android 8.1 et l'appli n'est pas publiée sur le Play Store
        disable += "OldTargetApi"
        // Les nouvelles versions des dépendances sont proposées par Dependabot
        disable += setOf("GradleDependency", "NewerVersionAvailable")
        // SecureRandom (sauvegardes, F30) n'est faible que jusqu'à Android 4.3 ; minSdk 26
        disable += "TrulyRandom"
    }
}

// Schémas de la base Room versionnés : base des migrations futures
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// AGP 9 compile le Kotlin lui-même : plus besoin du plugin kotlin-android
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:nlu"))
    implementation(project(":core:voice"))
    implementation(project(":core:support"))
    // v0.66 (Vera Mobile, M0) : liaison chiffrée avec le téléphone
    implementation(project(":core:sync"))
    implementation(project(":feature:greeting"))
    implementation(project(":feature:speed"))
    implementation(project(":feature:assistant"))
    implementation(project(":feature:followup"))
    implementation(project(":feature:launcher"))
    implementation(libs.androidx.room.runtime)
    // QR code de la fiche du véhicule, dessiné hors ligne (Apache 2.0)
    implementation(libs.zxing.core)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)

    // Captures d'écran des maquettes (Robolectric, graphismes natifs, Roborazzi)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
}

/**
 * Modèle vocal français de Vosk (Apache 2.0) : jamais dans Git, téléchargé une fois dans `models/`,
 * vérifié par son empreinte SHA-256, puis décompressé dans les assets générés (`model-fr`).
 */
abstract class PrepareVoskModel : DefaultTask() {
    @get:Input
    abstract val modelUrl: Property<String>

    @get:Input
    abstract val sha256: Property<String>

    @get:Internal
    abstract val cacheFile: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun prepare() {
        val zip = cacheFile.get().asFile
        if (!zip.isFile || digest(zip) != sha256.get()) download(zip)
        val target = outputDir.get().asFile.resolve("model-fr")
        target.deleteRecursively()
        target.mkdirs()
        ZipInputStream(zip.inputStream().buffered()).use { stream ->
            while (true) {
                val entry = stream.nextEntry ?: break
                val relative = entry.name.substringAfter('/')
                if (relative.isEmpty()) continue
                val out = target.resolve(relative)
                require(out.canonicalPath.startsWith(target.canonicalPath)) { "Entrée de zip invalide : ${entry.name}" }
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile.mkdirs()
                    out.outputStream().use { stream.copyTo(it) }
                }
            }
        }
        // Vosk recopie le modèle dans le stockage de l'appareil quand cet identifiant change
        target.resolve("uuid").writeText(sha256.get())
    }

    private fun download(zip: File) {
        zip.parentFile.mkdirs()
        logger.lifecycle("Téléchargement du modèle vocal : ${modelUrl.get()}")
        URI(modelUrl.get()).toURL().openStream().use { input -> zip.outputStream().use { input.copyTo(it) } }
        val actual = digest(zip)
        if (actual != sha256.get()) {
            zip.delete()
            throw GradleException("Empreinte SHA-256 inattendue pour le modèle vocal : $actual")
        }
    }

    private fun digest(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(1 shl 16)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                md.update(buffer, 0, read)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}

val prepareVoskModel = tasks.register<PrepareVoskModel>("prepareVoskModel") {
    modelUrl.set("https://alphacephei.com/vosk/models/vosk-model-small-fr-0.22.zip")
    sha256.set("cabf6180e177eb9b3a9a9d43a437bd5e549f3a7d09525e5d69a3fed787be12ad")
    cacheFile.set(rootProject.layout.projectDirectory.file("models/vosk-model-small-fr-0.22.zip"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(prepareVoskModel, PrepareVoskModel::outputDir)
    }
}
