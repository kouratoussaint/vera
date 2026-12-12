package com.fasosoft.vera

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.SystemClock
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import com.fasosoft.vera.core.voice.VoiceStatus
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.followup.Deadline
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.followup.FuelFill
import com.fasosoft.vera.feature.followup.MaintenanceTask
import com.fasosoft.vera.feature.followup.Odometer
import com.fasosoft.vera.feature.greeting.GreetingBuilder
import com.fasosoft.vera.feature.greeting.GreetingPhrases
import com.fasosoft.vera.feature.launcher.AppCategory
import com.fasosoft.vera.feature.launcher.AppEntry
import com.fasosoft.vera.feature.launcher.LauncherConfig
import com.fasosoft.vera.feature.launcher.Role
import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.feature.obd.ObdSnapshot
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings
import com.fasosoft.vera.launcher.FreeLayoutEditor
import com.fasosoft.vera.launcher.InstalledApps
import com.fasosoft.vera.launcher.LauncherActions
import com.fasosoft.vera.launcher.LauncherActivity
import com.fasosoft.vera.launcher.LauncherAppsActivity
import com.fasosoft.vera.launcher.LauncherScreen
import com.fasosoft.vera.launcher.LauncherSettingsActivity
import com.fasosoft.vera.launcher.LauncherTargets
import com.fasosoft.vera.launcher.LauncherUi
import com.fasosoft.vera.launcher.MediaNow
import com.fasosoft.vera.service.GpsStatus
import com.fasosoft.vera.service.ObdStatus
import com.fasosoft.vera.service.ObdUiState
import com.fasosoft.vera.service.TripState
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.VeraTheme
import com.fasosoft.vera.ui.home.HomeScreen
import com.fasosoft.vera.ui.home.HomeUi
import com.fasosoft.vera.ui.themeResource
import com.fasosoft.vera.ui.views.OrbState
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Captures du lanceur (maquettes Lanceur* du Labo) à 1280 × 800, dans les trois thèmes de nuit,
 * avec les valeurs d'exemple des maquettes et des applis d'autoradio fictives.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-mdpi")
class LanceurScreenshotTest {
    private val today = LocalDate.of(2026, 12, 9)
    private val greetings = GreetingBuilder(GreetingPhrases.loadFrench())

    /** Applis de la maquette « Toutes les applis ». */
    private val apps = listOf(
        "com.syu.music" to "Musique",
        "com.syu.radio" to "Radio FM",
        "com.google.android.apps.maps" to "Navigation",
        "com.syu.btphone" to "Téléphone",
        "com.syu.bluetooth" to "Bluetooth",
        "com.syu.video" to "Vidéo",
        "com.android.gallery3d" to "Galerie",
        "com.zjinnova.zlink" to "Recopie d’écran",
        "com.syu.eq" to "Égaliseur",
        "com.syu.camera" to "Caméra de recul",
        "com.android.documentsui" to "Fichiers",
        "org.mozilla.firefox" to "Navigateur",
        "com.android.deskclock" to "Horloge",
        "com.android.calculator2" to "Calculatrice",
        "com.syu.steer" to "Volant",
        "com.android.settings" to "Paramètres",
        "com.example.tierce" to "[Appli tierce]",
    )

    private val obd = ObdUiState(
        status = ObdStatus.CONNECTED,
        snapshot = ObdSnapshot(
            connected = true,
            readings = EngineReadings(
                coolantC = 89,
                rpm = 2_150,
                speedKmh = 72,
                voltage = 14.1,
                loadPercent = 34,
                fuelRateLh = 4.9,
                fuelLevelPercent = 62,
                ambientC = 31,
            ),
            codes = emptyList(),
            milOn = false,
        ),
    )

    private val followUp = FollowUp(
        odometer = Odometer(148_320, today),
        tasks = listOf(
            MaintenanceTask("vidange", "Vidange", "la vidange", 5_000, 6, 144_560, LocalDate.of(2026, 10, 20)),
        ),
        deadlines = emptyList(),
        fuel = listOf(
            FuelFill(1, LocalDate.of(2026, 11, 20), 147_000, 40.0, 34_000),
            FuelFill(2, LocalDate.of(2026, 12, 5), 147_600, 45.4, 38_600),
        ),
    )

    /** Lanceur dans chaque thème, de nuit puis de jour (v0.24 : contrôle du logo D). */
    @Test
    fun lanceur() = VeraTheme.entries.flatMap { listOf(it to false, it to true) }.forEach { (theme, day) ->
        launcher(theme, day, homeUi(), "lanceur_${theme.name.lowercase()}${if (day) "_jour" else ""}.png")
    }

    /**
     * v0.49 : bloc Voiture et bandeau en cas d'alerte — code défaut P0171, assurance dans 5 jours.
     */
    @Test
    fun lanceurAlerte() = VeraTheme.entries.forEach { theme ->
        val ui = homeUi().copy(
            obd = obd.copy(snapshot = obd.snapshot.copy(codes = listOf("P0171"), milOn = true)),
            followUp = followUp.copy(
                deadlines = listOf(Deadline("assurance", "Assurance", "l'assurance", today.plusDays(5))),
            ),
        )
        launcher(theme, false, ui, "lanceur_${theme.name.lowercase()}_alerte.png")
    }

    /**
     * v0.57 : accueil libre de Synapse — une disposition changée (vitesse et Vera échangées, bloc
     * Voiture agrandi, Trajet masqué), puis le mode édition avec un bloc masqué.
     */
    @Test
    fun synapseLibre() {
        val preferences = VeraPreferences(RuntimeEnvironment.getApplication())
        preferences.freeLayout =
            "speed:176,96,560,330,0;core:752,96,504,330,0;car:552,446,592,254,0;trip:940,446,316,254,1"
        launcher(VeraTheme.SYNAPSE, false, homeUi(), "lanceur_synapse_libre.png") { root ->
            FreeLayoutEditor(root, preferences)
        }
        preferences.freeLayout = null
        launcher(VeraTheme.SYNAPSE, false, homeUi(), "lanceur_synapse_edition.png") { root ->
            FreeLayoutEditor(root, preferences).apply {
                start()
                show("trip")
            }
        }
        preferences.freeLayout = "media:176,446,360,254,1"
        launcher(VeraTheme.SYNAPSE, true, homeUi(), "lanceur_synapse_edition_jour.png") { root ->
            FreeLayoutEditor(root, preferences).start()
        }
        preferences.freeLayout = null
    }

    private fun launcher(theme: VeraTheme, day: Boolean, ui: HomeUi, file: String, prepare: (View) -> Unit = {}) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val context = ContextThemeWrapper(activity, if (day) theme.dayStyle else theme.style)
        val root = LayoutInflater.from(
            context,
        ).inflate(context.themeResource(R.attr.veraLauncherLayout), FrameLayout(context), false)
        val home = HomeScreen(root, greetings, {}, {})
        val screen = LauncherScreen(root, greetings, NoActions)
        prepare(root)
        home.render(ui)
        val targets = LauncherTargets(context, InstalledApps(context)).apply { this.apps = entries() }
        screen.render(
            LauncherUi(
                home = ui,
                config = LauncherConfig(),
                media = media(theme),
                mediaAccess = true,
                phone = true,
                shortcuts = LauncherConfig().shortcuts(LauncherActivity.styleOf(theme)).map(targets::button),
            ),
        )
        capture(activity, context, root, file)
    }

    @Test
    fun applis() = VeraTheme.entries.forEach { theme ->
        install()
        useTheme(theme)
        val controller = Robolectric.buildActivity(LauncherAppsActivity::class.java).setup()
        controller.get().window.decorView.capture("applis_${theme.name.lowercase()}.png")
        controller.pause().stop().destroy()
    }

    @Test
    fun reglages() = VeraTheme.entries.forEach { theme ->
        install()
        useTheme(theme)
        val app = RuntimeEnvironment.getApplication()
        app.packageManager.setComponentEnabledSetting(
            ComponentName(app, "com.fasosoft.vera.launcher.HomeAlias"),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        val controller = Robolectric.buildActivity(LauncherSettingsActivity::class.java).setup()
        controller.get().window.decorView.capture("reglages_${theme.name.lowercase()}.png")
        controller.pause().stop().destroy()
    }

    /**
     * Thème des écrans ouverts : dans les préférences de l'appli de ce test et dans l'état partagé
     * (un objet Kotlin qui survit d'un test à l'autre), sinon l'écran se redessinerait sans fin.
     */
    private fun useTheme(theme: VeraTheme) {
        VeraPreferences(RuntimeEnvironment.getApplication()).theme = theme
        VeraState.updateTheme(theme)
    }

    private fun homeUi() = HomeUi(
        now = LocalDateTime.of(2026, 12, 9, 16, 51),
        firstName = "",
        speedKmh = 72,
        settings = SpeedSettings.defaults(SpeedPhrases.loadFrench()).withActiveProfile("route"),
        alerting = false,
        gps = GpsStatus.OK,
        obd = obd,
        trip = TripState(minutes = 24, km = 18.4, liters = 1.27),
        followUp = followUp,
        tankLiters = 50,
        voice = VoiceStatus.READY,
        wakeWord = true,
        backgroundLocation = true,
        orb = OrbState.IDLE,
    )

    /** La source de chaque maquette : Bluetooth (Aurore), radio FM (Carbone), clé USB (Harmattan). */
    private fun media(theme: VeraTheme): MediaNow {
        val (source, title, subtitle) = when (theme) {
            VeraTheme.CARBONE -> Triple("Radio FM", "98,0 MHz", "[Nom de la station]")
            VeraTheme.HARMATTAN -> Triple("Clé USB", "[Titre du morceau]", "[Artiste]")
            VeraTheme.LAGON, VeraTheme.SYNAPSE -> Triple("Clé USB", "Only You", "Ada Ehi")
            else -> Triple("Bluetooth", "[Titre du morceau]", "[Artiste]")
        }
        val position = if (theme == VeraTheme.HARMATTAN) 54_000L else 38_000L
        val duration = if (theme == VeraTheme.CARBONE) 0L else 100_000L
        return MediaNow(
            packageName = "com.syu.music",
            source = source,
            title = title,
            subtitle = subtitle,
            art = null,
            playing = true,
            position = position,
            positionAt = SystemClock.elapsedRealtime(),
            speed = 0f,
            duration = duration,
        )
    }

    private fun entries() = apps.map { (pkg, label) ->
        AppEntry(
            pkg,
            "$pkg.Main",
            label,
            if (pkg.endsWith("music")) AppCategory.AUDIO else AppCategory.UNDEFINED,
            when (pkg) {
                "com.google.android.apps.maps" -> setOf(Role.MAPS)
                "com.android.settings" -> setOf(Role.SETTINGS)
                else -> emptySet()
            },
        )
    }

    /** Déclare les applis fictives auprès d'Android (Robolectric) ; Vera y est déjà par son manifeste. */
    @Suppress("DEPRECATION")
    private fun install() {
        val app = RuntimeEnvironment.getApplication()
        val pm = shadowOf(app.packageManager)
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps.forEach { (pkg, label) ->
            pm.addResolveInfoForIntent(
                launcher,
                ResolveInfo().apply {
                    nonLocalizedLabel = label
                    activityInfo = ActivityInfo().apply {
                        packageName = pkg
                        name = "$pkg.Main"
                        applicationInfo = ApplicationInfo().apply { packageName = pkg }
                    }
                },
            )
        }
    }

    private fun capture(activity: ComponentActivity, context: Context, root: View, file: String) {
        val frame = FrameLayout(context).apply { background = windowBackground(context) }
        frame.addView(root)
        activity.setContentView(frame)
        frame.measure(
            View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY),
        )
        frame.layout(0, 0, WIDTH, HEIGHT)
        frame.captureRoboImage(file)
    }

    private fun View.capture(file: String) {
        measure(
            View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY),
        )
        layout(0, 0, WIDTH, HEIGHT)
        this.captureRoboImage(file)
    }

    private fun windowBackground(context: Context) = TypedValue().let {
        context.theme.resolveAttribute(android.R.attr.windowBackground, it, true)
        context.getDrawable(it.resourceId)
    }

    private object NoActions : LauncherActions {
        override fun talk() = Unit

        override fun navigation() = Unit

        override fun car() = Unit

        override fun settings() = Unit

        override fun apps() = Unit

        override fun vehicle() = Unit

        override fun mediaBlock() = Unit

        override fun shortcut(index: Int) = Unit

        override fun pickShortcut(index: Int) = Unit
    }

    private companion object {
        const val WIDTH = 1280
        const val HEIGHT = 800
    }
}
