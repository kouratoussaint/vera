package com.fasosoft.vera

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.greeting.GreetingBuilder
import com.fasosoft.vera.feature.greeting.GreetingPhrases
import com.fasosoft.vera.followup.FollowUpActivity
import com.fasosoft.vera.fuel.FuelActivity
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.listening.VoiceKeys
import com.fasosoft.vera.obd.EngineActivity
import com.fasosoft.vera.ui.CompatibilityActivity
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.home.HomeNotices
import com.fasosoft.vera.ui.home.HomeOverlays
import com.fasosoft.vera.ui.home.HomeScreen
import com.fasosoft.vera.ui.home.homeChanges
import com.fasosoft.vera.ui.home.homeUi
import com.fasosoft.vera.ui.themeResource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Accueil : une mise en page par thème (maquettes du Labo, `?attr/veraHomeLayout`), une seule
 * logique ([HomeScreen]). Par-dessus : écran de conduite (F27), écran de veille (F31) et alerte.
 */
class MainActivity : VeraActivity() {
    private lateinit var preferences: VeraPreferences
    private lateinit var home: HomeScreen
    private lateinit var overlays: HomeOverlays
    private val greetings by lazy { GreetingBuilder(GreetingPhrases.loadFrench()) }

    private val notices = HomeNotices(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = layoutInflater.inflate(themeResource(R.attr.veraHomeLayout), null)
        setContentView(root)
        preferences = VeraPreferences(this)
        home =
            HomeScreen(root, greetings, { ListeningActivity.open(this, findViewById(R.id.homeOrb)) }, notices::handle)
        root.findViewById<DockView>(R.id.dock).bind(this, DockView.Destination.HOME, withTalk = !home.hasTalkButton)
        overlays = HomeOverlays(root, greetings) { ListeningActivity.open(this) }
        links(root)

        notices.start()
        observeState()
        // F34 : au premier lancement, l'assistant vérifie que l'autoradio convient
        if (!preferences.compatibilityDone && savedInstanceState == null) {
            startActivity(Intent(this, CompatibilityActivity::class.java))
        }
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        overlays.touched()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (VoiceKeys.isVoiceKey(keyCode)) {
            ListeningActivity.open(this)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { homeChanges().collect { refresh() } }
                // L'heure avance, l'écran de conduite se referme sans GPS, l'écran de veille s'ouvre
                launch {
                    while (true) {
                        delay(TICK_MS)
                        refresh()
                    }
                }
            }
        }
    }

    /** Chaque bloc de l'accueil mène à son écran : carburant, suivi, moteur, santé. */
    private fun links(root: View) {
        mapOf(
            R.id.homeFuelPanel to FuelActivity::class.java,
            R.id.homeMaintenancePanel to FollowUpActivity::class.java,
            R.id.homeDeadlinePanel to FollowUpActivity::class.java,
            R.id.homeEnginePanel to EngineActivity::class.java,
            R.id.homeStats to EngineActivity::class.java,
            R.id.homeChipObd to EngineActivity::class.java,
        ).forEach { (id, screen) ->
            root.findViewById<View>(id)?.setOnClickListener { startActivity(Intent(this, screen)) }
        }
    }

    private fun refresh() {
        home.render(homeUi(this, preferences))
        overlays.render(preferences)
    }

    private companion object {
        const val TICK_MS = 5_000L
    }
}
