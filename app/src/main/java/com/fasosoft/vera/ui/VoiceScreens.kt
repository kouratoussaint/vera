package com.fasosoft.vera.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.fasosoft.vera.audio.AudioSettingsActivity
import com.fasosoft.vera.core.support.SoundMode
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.assistant.AssistantReply
import com.fasosoft.vera.followup.FollowUpActivity
import com.fasosoft.vera.fuel.FuelActivity
import com.fasosoft.vera.launcher.FreeLayoutEditor
import com.fasosoft.vera.launcher.LauncherActivity
import com.fasosoft.vera.obd.EngineActivity
import com.fasosoft.vera.obd.ObdActivity
import com.fasosoft.vera.phone.PhonesActivity
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.service.VoiceTuningState
import com.fasosoft.vera.service.tryAlert
import com.fasosoft.vera.speed.SpeedSettingsActivity
import com.fasosoft.vera.support.BackupActivity
import com.fasosoft.vera.support.DataActivity
import com.fasosoft.vera.support.DiagnosticActivity
import com.fasosoft.vera.support.DriveActivity
import com.fasosoft.vera.support.GuideActivity
import com.fasosoft.vera.support.InternetActivity
import com.fasosoft.vera.support.LicencesActivity
import com.fasosoft.vera.support.PhrasesActivity
import com.fasosoft.vera.support.UpdateActivity
import com.fasosoft.vera.support.WhatsNewActivity
import com.fasosoft.vera.trials.TrialsActivity
import com.fasosoft.vera.trips.TripReportActivity
import com.fasosoft.vera.trips.TripsActivity
import com.fasosoft.vera.vehicle.AirActivity
import com.fasosoft.vera.vehicle.CanActivity
import com.fasosoft.vera.vehicle.ChecksActivity
import com.fasosoft.vera.vehicle.GarageActivity
import com.fasosoft.vera.vehicle.GarageReportActivity
import com.fasosoft.vera.vehicle.VehicleActivity
import com.fasosoft.vera.vehicle.VehicleHealthActivity
import com.fasosoft.vera.welcome.WelcomeActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Écrans et réglages de Vera à la voix (v0.27) : « ouvre le suivi », « mode nuit », « parle plus
 * lentement »… et l'écran ouvert, pour « qu'est-ce que je peux dire ici ? ».
 */
object VoiceScreens {
    private const val EDIT_HOME = "accueil-edition"
    private const val PAIR_PHONE = "associer-telephone"

    private val screens: Map<String, Class<out Activity>> = mapOf(
        "accueil" to LauncherActivity::class.java,
        "suivi" to FollowUpActivity::class.java,
        "carburant" to FuelActivity::class.java,
        "trajets" to TripsActivity::class.java,
        "moteur" to EngineActivity::class.java,
        "obd" to ObdActivity::class.java,
        "sante" to VehicleHealthActivity::class.java,
        "fiche" to VehicleActivity::class.java,
        "vitesse" to SpeedSettingsActivity::class.java,
        "reglages" to SettingsActivity::class.java,
        "apparence" to ThemeSettingsActivity::class.java,
        "son" to AudioSettingsActivity::class.java,
        "garage" to GarageActivity::class.java,
        "rapport" to GarageReportActivity::class.java,
        "sauvegarde" to BackupActivity::class.java,
        "journal" to DiagnosticActivity::class.java,
        "essais" to TrialsActivity::class.java,
        "mise-a-jour" to UpdateActivity::class.java,
        "compatibilite" to CompatibilityActivity::class.java,
        // v0.43 : Voiture (barre du bas) et réglages avancés
        "voiture" to CarActivity::class.java,
        // v0.58 : l'ancien « Avancé » mène au Diagnostic
        "avance" to DiagnosticSettingsActivity::class.java,
        "annonces" to AnnouncementsActivity::class.java,
        "conduite-reglages" to DrivingSettingsActivity::class.java,
        "en-ligne" to OnlineSettingsActivity::class.java,
        "a-propos" to AboutActivity::class.java,
        // v0.45
        "donnees" to DataActivity::class.java,
        "nouveautes" to WhatsNewActivity::class.java,
        "licences" to LicencesActivity::class.java,
        "demarrage" to WelcomeActivity::class.java,
        "internet" to InternetActivity::class.java,
        "guide" to GuideActivity::class.java,
        "drive" to DriveActivity::class.java,
        "can" to CanActivity::class.java,
        "bilan-trajet" to TripReportActivity::class.java,
        "controles" to ChecksActivity::class.java,
        // v0.59
        "clim-ecran" to AirActivity::class.java,
        // v0.61
        EDIT_HOME to LauncherActivity::class.java,
        "que-dire" to PhrasesActivity::class.java,
        // v0.69 : « téléphones associés », et « associe mon téléphone » qui affiche aussitôt le QR code
        "telephones" to PhonesActivity::class.java,
        PAIR_PHONE to PhonesActivity::class.java,
    )

    private val current = MutableStateFlow<String?>(null)

    /** Écran de Vera au premier plan (« suivi », « accueil »…), null hors de Vera. */
    val screen: StateFlow<String?> = current.asStateFlow()

    /** Change à chaque réglage qui demande de redessiner les écrans (taille du texte). */
    private val refreshes = MutableStateFlow(0)
    val refresh: StateFlow<Int> = refreshes.asStateFlow()

    /** Un écran de Vera passe au premier plan ; l'écran d'écoute garde celui d'en dessous. */
    fun shown(activity: Activity) {
        val id = if (activity is LauncherActivity) {
            "accueil"
        } else {
            screens.entries.firstOrNull {
                it.value ==
                    activity.javaClass
            }?.key
        }
        if (id != null) current.value = id
    }

    fun hidden() {
        current.value = null
    }

    /** Exécute une action de la voix qui touche aux écrans ou aux réglages de Vera. */
    fun perform(context: Context, action: AssistantReply.Action) {
        when (action) {
            is AssistantReply.Action.OpenScreen -> open(context, action.screen)
            is AssistantReply.Action.ChangeSetting -> apply(context, action.setting)
            else -> Unit
        }
    }

    /** Ouvre l'écran [id] ; faux s'il est inconnu. */
    fun open(context: Context, id: String): Boolean {
        val type = screens[id] ?: return false
        val intent = Intent(context, type).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT,
        )
        // v0.61 : l'accueil en mode modification (Synapse)
        if (id == EDIT_HOME) intent.putExtra(FreeLayoutEditor.EXTRA_EDIT, true)
        if (id == PAIR_PHONE) intent.putExtra(PhonesActivity.EXTRA_PAIR, true)
        context.startActivity(intent)
        return true
    }

    /** Applique le réglage [id] dicté (« jour », « nuit », « lent », « sons-off », « texte-plus »…). */
    fun apply(context: Context, id: String) {
        val preferences = VeraPreferences(context)
        when (id) {
            "jour", "nuit", "auto" -> {
                preferences.dayNight = when (id) {
                    "jour" -> DayNightMode.DAY
                    "nuit" -> DayNightMode.NIGHT
                    else -> DayNightMode.AUTO
                }
                DayNight.refresh(context)
            }
            "lent" -> VoiceTuningState.update { it.slower() }
            "rapide" -> VoiceTuningState.update { it.faster() }
            "sons-off", "sons-on", "sons-discrets" -> VoiceTuningState.update {
                it.copy(
                    sounds = if (id ==
                        "sons-off"
                    ) {
                        SoundMode.OFF
                    } else if (id == "sons-on") {
                        SoundMode.ON
                    } else {
                        SoundMode.DISCREET
                    },
                )
            }
            "texte-plus", "texte-moins" -> textSize(preferences, if (id == "texte-plus") 1 else -1)
            "conduite-on", "conduite-off" -> preferences.drivingMode = id == "conduite-on"
            "appels-on", "appels-off", "interruption-on", "interruption-off", "clim-on", "clim-off", "essai-signal" ->
                toggle(context, preferences, id)
        }
    }

    /** Redessine tous les écrans ouverts (fond d'écran changé, v0.31). */
    fun refreshAll() {
        refreshes.value += 1
    }

    /**
     * Interrupteurs : annonce des appels (v0.39), interruption à la voix (v0.42, essai), clim (v0.54) ;
     * v0.64 : « essaie le signal » fait entendre l'alerte de vitesse.
     */
    private fun toggle(context: Context, preferences: VeraPreferences, id: String) {
        val on = id.endsWith("-on")
        when {
            id == "essai-signal" -> VeraService.tryAlert(context)
            id.startsWith("appels") -> preferences.announceCalls = on
            id.startsWith("clim") -> preferences.announceAir = on
            else -> preferences.voiceInterrupt = on
        }
    }

    private fun textSize(preferences: VeraPreferences, step: Int) {
        val sizes = TextSize.entries
        val next = sizes[(preferences.textSize.ordinal + step).coerceIn(0, sizes.lastIndex)]
        if (next == preferences.textSize) return
        preferences.textSize = next
        refreshes.value += 1
    }
}
