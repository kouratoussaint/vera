package com.fasosoft.vera.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.greeting.GreetingBuilder
import com.fasosoft.vera.feature.greeting.GreetingPhrases
import com.fasosoft.vera.feature.launcher.LauncherStyle
import com.fasosoft.vera.feature.launcher.ShortcutKind
import com.fasosoft.vera.feature.launcher.ShortcutResolver
import com.fasosoft.vera.feature.launcher.ShortcutTarget
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.ui.CarActivity
import com.fasosoft.vera.ui.SettingsActivity
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.VeraTheme
import com.fasosoft.vera.ui.home.HomeNotices
import com.fasosoft.vera.ui.home.HomeOverlays
import com.fasosoft.vera.ui.home.HomeScreen
import com.fasosoft.vera.ui.home.homeChanges
import com.fasosoft.vera.ui.home.homeUi
import com.fasosoft.vera.ui.themeResource
import com.fasosoft.vera.vehicle.VehicleHealthActivity
import com.fasosoft.vera.welcome.FirstRun
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * L'accueil de Vera (v0.43 : le seul) et, sur option, l'écran d'accueil de l'autoradio (ADR 0014,
 * maquettes Lanceur* du Labo) : Vera et la vitesse, la musique en cours, la navigation, le
 * véhicule, huit raccourcis et la barre du bas. Quand Vera est l'écran d'accueil de l'autoradio,
 * le bouton Retour ne le ferme pas.
 */
class LauncherActivity :
    VeraActivity(),
    LauncherActions {
    override val showsHealth = true
    override val showsDriving = false
    override val showsSpeedAlert = false
    private val notices = HomeNotices(this)
    private val greetings by lazy { GreetingBuilder(GreetingPhrases.loadFrench()) }
    private lateinit var preferences: VeraPreferences
    private lateinit var store: LauncherStore
    private lateinit var targets: LauncherTargets
    private lateinit var picker: ShortcutPicker
    private lateinit var home: HomeScreen
    private lateinit var screen: LauncherScreen
    private lateinit var overlays: HomeOverlays
    private val style by lazy { styleOf(preferences.theme) }
    private var lastUi: LauncherUi? = null

    /** v0.57 : accueil libre du thème Synapse, `null` dans les autres thèmes. */
    private var freeLayout: FreeLayoutEditor? = null

    private val packages = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = reloadApps()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = layoutInflater.inflate(themeResource(R.attr.veraLauncherLayout), null)
        setContentView(root)
        preferences = VeraPreferences(this)
        store = LauncherStore(this)
        targets = LauncherTargets(this, InstalledApps(this))
        picker = ShortcutPicker(this, targets, store, style)
        home = HomeScreen(root, greetings, ::talk, notices::handle)
        screen = LauncherScreen(root, greetings, this)
        overlays = HomeOverlays(root, greetings, ::talk)
        freeLayout = root.findViewById<View>(R.id.synapseCanvas)?.let { FreeLayoutEditor(root, preferences) }
        FreeLayoutEditor.fromVoice(this, freeLayout, intent)
        // Écran d'accueil de l'autoradio : Retour ne mène nulle part ; sinon (v0.43, accueil de
        // Vera seulement), Retour rend la main au lanceur d'origine
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(LauncherMode.isDefault(this)) {
                override fun handleOnBackPressed() = Unit
            },
        )
        // v0.45 : démarrage guidé la première fois (il demande lui-même les autorisations, avec leur
        // raison), sinon « Quoi de neuf » après une mise à jour
        val guided = savedInstanceState == null && FirstRun.open(this, preferences)
        if (preferences.welcomeDone && !guided) notices.start() else VeraService.start(this)
        observe()
    }

    override fun onStart() {
        super.onStart()
        registerReceiver(
            packages,
            IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addDataScheme("package")
            },
        )
        reloadApps()
        MusicKeeper.homeShown(this, store.config.keepMusic)
    }

    override fun onStop() {
        MusicKeeper.homeHidden()
        unregisterReceiver(packages)
        super.onStop()
    }

    override fun onPause() {
        freeLayout?.stop()
        super.onPause()
    }

    /** v0.61 : « Vera, modifie l'accueil » alors que l'accueil est déjà ouvert. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        FreeLayoutEditor.fromVoice(this, freeLayout, intent)
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        overlays.touched()
    }

    override fun onVoiceKey() = talk()

    private fun observe() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { merge(homeChanges(), MediaState.now.map { }).collect { refresh() } }
                launch {
                    var seconds = 0L
                    while (true) {
                        delay(MEDIA_TICK_MS)
                        seconds += MEDIA_TICK_MS
                        if (seconds % TICK_MS == 0L) {
                            refresh()
                        } else if (MediaState.now.value?.playing == true) {
                            // v0.16 : la barre d'avancement de la musique avance chaque seconde
                            lastUi?.let { screen.renderMedia(it.copy(media = MediaState.now.value)) }
                        }
                    }
                }
            }
        }
    }

    private fun reloadApps() {
        lifecycleScope.launch {
            withContext(Dispatchers.Default) { targets.reload() }
            refresh()
        }
    }

    private fun refresh() {
        val config = store.config
        val ui = homeUi(this, preferences)
        home.render(ui)
        val launcherUi = LauncherUi(
            home = ui,
            config = config,
            media = MediaState.now.value,
            mediaAccess = MediaState.hasAccess(this),
            phone = PhoneLink.connected(this),
            shortcuts = config.shortcuts(style).map(targets::button),
        )
        lastUi = launcherUi
        freeLayout?.onSpeed(ui.speedKmh)
        screen.render(launcherUi)
        overlays.render(preferences)
    }

    override fun talk() = ListeningActivity.open(this, findViewById(R.id.launcherOrb))

    override fun navigation() = openKind(ShortcutKind.NAVIGATION)

    override fun car() = startActivity(Intent(this, CarActivity::class.java))

    override fun settings() = startActivity(Intent(this, SettingsActivity::class.java))

    override fun apps() = startActivity(Intent(this, LauncherAppsActivity::class.java))

    override fun vehicle() = startActivity(Intent(this, VehicleHealthActivity::class.java))

    override fun mediaBlock() {
        val playing = MediaState.now.value
        when {
            !MediaState.hasAccess(this) -> startActivity(MediaState.accessSettings())
            playing != null -> packageManager.getLaunchIntentForPackage(playing.packageName)?.let(::startActivity)
            else -> openKind(ShortcutKind.MUSIC)
        }
    }

    override fun shortcut(index: Int) {
        val target = store.config.shortcuts(style)[index]
        if (targets.open(this, target)) return
        val name = targets.button(target).label
        Toast.makeText(this, getString(R.string.launcher_missing, name), Toast.LENGTH_LONG).show()
        pickShortcut(index)
    }

    override fun pickShortcut(index: Int) = picker.pick(index, ::refresh)

    /** Le raccourci réglé pour cette sorte s'il y en a un, sinon l'appli trouvée sur l'autoradio. */
    private fun openKind(kind: ShortcutKind) {
        val shortcuts = store.config.shortcuts(style)
        val chosen = shortcuts.firstOrNull { target ->
            target == ShortcutTarget.Auto(kind) ||
                (target is ShortcutTarget.App && targets.app(target)?.let(ShortcutResolver::kindOf) == kind)
        } ?: ShortcutTarget.Auto(kind)
        if (targets.open(this, chosen)) return
        Toast.makeText(
            this,
            getString(R.string.launcher_missing, getString(targets.label(kind))),
            Toast.LENGTH_LONG,
        ).show()
        apps()
    }

    companion object {
        private const val TICK_MS = 5_000L
        private const val MEDIA_TICK_MS = 1_000L

        fun styleOf(theme: VeraTheme): LauncherStyle = when (theme) {
            VeraTheme.CARBONE -> LauncherStyle.CARBONE
            VeraTheme.HARMATTAN -> LauncherStyle.HARMATTAN
            VeraTheme.LAGON -> LauncherStyle.LAGON
            VeraTheme.NEON -> LauncherStyle.NEON
            VeraTheme.CADRAN -> LauncherStyle.CADRAN
            VeraTheme.HORIZON -> LauncherStyle.HORIZON
            VeraTheme.COURSE -> LauncherStyle.COURSE
            VeraTheme.SYNAPSE -> LauncherStyle.SYNAPSE
            else -> LauncherStyle.AURORE
        }

        /** Ouvre le lanceur depuis le service (retour après 30 s d'arrêt). */
        fun open(context: Context) {
            context.startActivity(
                Intent(context, LauncherActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
