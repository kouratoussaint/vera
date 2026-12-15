package com.fasosoft.vera.mobile

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.ScrollView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import com.fasosoft.vera.mobile.changes.Plurals
import com.fasosoft.vera.mobile.databinding.ActivityMainBinding
import com.fasosoft.vera.mobile.motion.Easing
import com.fasosoft.vera.mobile.motion.enterScreen
import com.fasosoft.vera.mobile.navigation.BackStack
import com.fasosoft.vera.mobile.navigation.ExitGuard
import com.fasosoft.vera.mobile.pairing.LinkWatch
import com.fasosoft.vera.mobile.reminders.Reminders
import com.fasosoft.vera.mobile.screens.FollowupScreen
import com.fasosoft.vera.mobile.screens.FuelScreen
import com.fasosoft.vera.mobile.screens.HomeScreen
import com.fasosoft.vera.mobile.screens.LinkActions
import com.fasosoft.vera.mobile.screens.ScreenActions
import com.fasosoft.vera.mobile.screens.SettingsScreen
import com.fasosoft.vera.mobile.screens.TripsScreen
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.sound.SoundPlayer
import com.fasosoft.vera.mobile.ui.GlowDrawable
import com.fasosoft.vera.mobile.ui.Haptics
import com.fasosoft.vera.mobile.ui.PullToSync
import com.fasosoft.vera.mobile.ui.Tab
import com.fasosoft.vera.mobile.ui.Toaster

/**
 * Vera Mobile : l'appli d'après les maquettes du Labo. Sans Vera associée, elle ouvre d'abord
 * l'association ([PairingActivity]). Cinq onglets dans la barre du bas ; chaque changement d'onglet
 * fait glisser l'écran depuis le côté de l'onglet choisi ; le bouton retour ramène à l'onglet
 * précédent, et depuis l'accueil quitte l'appli sur double appui. La liaison est vérifiée à l'ouverture ;
 * les données restent d'exemple jusqu'à la synchronisation (lot M1).
 */
class MainActivity :
    VeraActivity(),
    ScreenActions {
    private lateinit var binding: ActivityMainBinding
    private lateinit var sounds: SoundPlayer
    private lateinit var toaster: Toaster
    private var current = Tab.HOME
    private var history = BackStack<Tab>()
    private val exit = ExitGuard { SystemClock.elapsedRealtime() }
    override val link = LinkWatch(this)
    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) Reminders.run(this)
    }
    private val forms = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            result.data?.getStringExtra(FuelEntryActivity.EXTRA_MESSAGE)?.let(::toast)
            refresh()
            // Vera à portée : le changement part tout de suite
            link.check(asked = false)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!PairingStore.paired(this)) {
            startActivity(Intent(this, PairingActivity::class.java))
            finish()
            return
        }
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.background = GlowDrawable(this)
        sounds = SoundPlayer(this)
        toaster = Toaster(binding.toast.root, binding.toast.toastText)
        current = savedInstanceState?.getString(STATE_TAB)?.let(::tab)
            ?: intent.getStringExtra(EXTRA_TAB)?.let(::tab) ?: Tab.HOME
        history = BackStack(savedInstanceState?.getStringArrayList(STATE_HISTORY).orEmpty().mapNotNull(::tab))
        binding.tabs.onSelect = ::go
        binding.tabs.select(current, animate = false)
        show(current, direction = 0)
        if (savedInstanceState == null && intent.getBooleanExtra(EXTRA_PAIRED, false)) {
            toast(getString(R.string.toast_paired))
        }
        // Données nouvelles : l'écran ouvert se redessine avec elles (sauf Réglages)
        link.onData = {
            show(current, direction = 0)
            if (link.lastApplied > 0) toast(Plurals.applied(link.lastApplied))
        }
        link.check(asked = false)
        Reminders.schedule(this)
        if (savedInstanceState == null && AppPrefs(this).reminders) askNotifications(onlyOnce = true)
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = back()
            },
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_TAB, current.name)
        outState.putStringArrayList(STATE_HISTORY, ArrayList(history.items.map { it.name }))
    }

    override fun go(tab: Tab) {
        if (tab == current) return
        history.move(current, tab)
        if (tab == Tab.HOME) history.clear()
        open(tab)
    }

    /**
     * Retour : l'onglet précédent, sinon l'accueil ; depuis l'accueil, un premier appui avertit
     * (message en haut) et un second dans les 2 s quitte l'appli.
     */
    private fun back() {
        val previous = history.back() ?: Tab.HOME.takeIf { current != Tab.HOME }
        when {
            previous != null -> open(previous)
            exit.press() -> finish()
            else -> {
                Haptics.tap(binding.root)
                toast(getString(R.string.back_again))
            }
        }
    }

    private fun open(tab: Tab) {
        exit.reset()
        val direction = Easing.direction(current.ordinal, tab.ordinal)
        current = tab
        play(Sound.NAV)
        binding.tabs.select(tab)
        show(tab, direction)
    }

    override fun play(sound: Sound) = sounds.play(sound)

    override fun toast(text: CharSequence) = toaster.show(text)

    override fun open(intent: Intent) = forms.launch(intent)

    override fun refresh() = show(current, direction = 0)

    override fun askNotifications() = askNotifications(onlyOnce = false)

    override fun restyle() = recreate()

    /** Android 13 et plus : les rappels demandent l'autorisation des notifications. */
    private fun askNotifications(onlyOnce: Boolean) {
        val prefs = getSharedPreferences(ASKED_PREFS, MODE_PRIVATE)
        if (Reminders.allowed(this) || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (onlyOnce && prefs.getBoolean(ASKED, false)) return
        prefs.edit().putBoolean(ASKED, true).apply()
        notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun forgetVera() = Forget.run(this, ::toast)

    private fun show(tab: Tab, direction: Int) {
        link.clear()
        binding.screen.removeAllViews()
        val view: View = when (tab) {
            Tab.HOME -> HomeScreen.create(layoutInflater, binding.screen, this)
            Tab.FOLLOWUP -> FollowupScreen.create(layoutInflater, binding.screen, this)
            Tab.FUEL -> FuelScreen.create(layoutInflater, binding.screen, this)
            Tab.TRIPS -> TripsScreen.create(layoutInflater, binding.screen, this)
            Tab.SETTINGS -> SettingsScreen.create(layoutInflater, binding.screen, this)
        }
        binding.screen.addView(view)
        // 0.18 : tirer vers le bas synchronise (pas sur Réglages, qui a son bouton)
        if (tab != Tab.SETTINGS &&
            view is ScrollView
        ) {
            PullToSync.attach(view, binding.screen) { LinkActions.sync(this) }
        }
        if (direction != 0) view.enterScreen(direction)
    }

    companion object {
        /** Ouverte juste après l'association : message « Vera associée ». */
        const val EXTRA_PAIRED = "associee"

        /** Onglet à ouvrir (notification d'un rappel : Suivi). */
        const val EXTRA_TAB = "onglet_ouvrir"
        private const val ASKED_PREFS = "vera_mobile_demandes"
        private const val ASKED = "notifications"
        private const val STATE_TAB = "onglet"
        private const val STATE_HISTORY = "onglets_precedents"

        private fun tab(name: String) = Tab.entries.firstOrNull { it.name == name }
    }
}
