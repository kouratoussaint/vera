package com.fasosoft.vera.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.fasosoft.vera.BuildConfig
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.SoundMode
import com.fasosoft.vera.core.support.TrialResult
import com.fasosoft.vera.core.support.Trials
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.followup.TripPlaces
import com.fasosoft.vera.service.AlertOverlay
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.service.VoiceTuningState
import com.fasosoft.vera.speed.SpeedSettingsActivity
import com.fasosoft.vera.support.DataActivity
import com.fasosoft.vera.support.DiagnosticActivity
import com.fasosoft.vera.support.GuideActivity
import com.fasosoft.vera.support.InternetActivity
import com.fasosoft.vera.support.LicencesActivity
import com.fasosoft.vera.support.TrialStore
import com.fasosoft.vera.support.UpdateActivity
import com.fasosoft.vera.support.WhatsNewActivity
import com.fasosoft.vera.trials.TrialsActivity
import com.fasosoft.vera.vehicle.CanActivity
import com.fasosoft.vera.welcome.WelcomeActivity

private fun VeraActivity.screen(title: Int, value: String, target: Class<*>) =
    SettingsEntry(title, value) { startActivity(Intent(this, target)) }

private fun VeraActivity.toggle(title: Int, on: Boolean, change: (Boolean) -> Unit, after: () -> Unit) =
    SettingsEntry(title, getString(if (on) R.string.settings_on else R.string.settings_off), on) {
        change(!on)
        after()
    }

/** Conduite (v0.58) : alertes de vitesse, mode conduite, écran de veille. */
class DrivingSettingsActivity : SettingsGroupActivity() {
    override val titleRes = R.string.settings_tile_driving

    override fun columns(): SettingsColumns {
        val preferences = VeraPreferences(this)
        val profile = VeraState.speedSettings.value.activeProfile
        val driving =
            if (preferences.drivingMode) R.string.settings_hub_driving_on else R.string.settings_hub_driving_off
        val clock = if (preferences.screenSaver) R.string.settings_hub_clock_on else R.string.settings_hub_clock_off
        val places = preferences.tripPlaces
        return SettingsColumns(
            R.string.group_driving_speed,
            listOf(
                screen(
                    R.string.settings_tile_speed,
                    getString(R.string.speed_profile_chip, profile.name, profile.limitKmh),
                    SpeedSettingsActivity::class.java,
                ),
                // v0.67 : l'alerte par-dessus les autres applis demande une autorisation Android
                SettingsEntry(
                    R.string.overlay_title,
                    getString(if (AlertOverlay.allowed(this)) R.string.overlay_on else R.string.overlay_off),
                ) {
                    SystemScreens.open(
                        this,
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")),
                    )
                },
                // v0.62 : positions gardées avec les trajets, au choix du conducteur
                SettingsEntry(
                    R.string.trip_places_title,
                    getString(R.string.trip_places_value, getString(placesLabel(places))),
                    action = R.string.launcher_change,
                ) {
                    preferences.tripPlaces = TripPlaces.entries[(places.ordinal + 1) % TripPlaces.entries.size]
                    render()
                },
                // v0.70 : positions copiées sur les téléphones associés, seulement si le conducteur l'autorise
                toggle(R.string.phone_places_title, preferences.phonePlaces, {
                    preferences.phonePlaces = it
                }, ::render),
            ),
            R.string.group_driving_screen,
            listOf(
                SettingsEntry(R.string.settings_hub_driving, getString(driving), preferences.drivingMode) {
                    preferences.drivingMode = !preferences.drivingMode
                    render()
                },
                SettingsEntry(R.string.settings_hub_clock, getString(clock), preferences.screenSaver) {
                    preferences.screenSaver = !preferences.screenSaver
                    render()
                },
            ),
        )
    }
}

/** v0.62 : nom du choix des positions des trajets. */
internal fun placesLabel(places: TripPlaces): Int = when (places) {
    TripPlaces.OFF -> R.string.trip_places_off
    TripPlaces.ENDS -> R.string.trip_places_ends
    TripPlaces.TRACK -> R.string.trip_places_track
}

/** Annonces de Vera (v0.58) : tout ce que Vera dit d'elle-même, et ses sons. */
class AnnouncementsActivity : SettingsGroupActivity() {
    override val titleRes = R.string.settings_tile_announce

    override fun columns(): SettingsColumns {
        val p = VeraPreferences(this)
        val sounds = VoiceTuningState.current.value.sounds
        return SettingsColumns(
            R.string.group_announce_spoken,
            listOf(
                toggle(R.string.announce_seatbelt, p.seatbeltReminder, { p.seatbeltReminder = it }, ::render),
                toggle(R.string.announce_calls, p.announceCalls, { p.announceCalls = it }, ::render),
                toggle(R.string.announce_air, p.announceAir, { p.announceAir = it }, ::render),
                toggle(R.string.trip_report_auto, p.tripReportAuto, { p.tripReportAuto = it }, ::render),
                toggle(R.string.announce_checks, p.checksReminder, { p.checksReminder = it }, ::render),
                toggle(R.string.announce_break, p.breakReminder, { p.breakReminder = it }, ::render),
                toggle(R.string.announce_bluetooth, p.bluetoothReminder, { p.bluetoothReminder = it }, ::render),
            ),
            R.string.group_announce_sounds,
            listOf(
                SettingsEntry(
                    R.string.sounds_label,
                    getString(R.string.sounds_value, getString(soundLabel(sounds))),
                    action = R.string.launcher_change,
                ) {
                    val next = SoundMode.entries[(sounds.ordinal + 1) % SoundMode.entries.size]
                    VoiceTuningState.update { it.copy(sounds = next) }
                    render()
                },
            ),
        )
    }

    private fun soundLabel(mode: SoundMode) = when (mode) {
        SoundMode.ON -> R.string.sounds_on
        SoundMode.DISCREET -> R.string.sounds_discreet
        SoundMode.OFF -> R.string.sounds_off
    }
}

/** Diagnostic (v0.58) : essais, journal, boîtier CAN, compatibilité, démarrage guidé. */
class DiagnosticSettingsActivity : SettingsGroupActivity() {
    override val titleRes = R.string.settings_tile_diagnostic

    override fun columns(): SettingsColumns = SettingsColumns(
        R.string.group_diag_tests,
        listOf(
            screen(R.string.settings_hub_trials, trialsValue(), TrialsActivity::class.java),
            screen(
                R.string.settings_hub_log,
                getString(R.string.settings_hub_log_value),
                DiagnosticActivity::class.java,
            ),
        ),
        R.string.group_diag_radio,
        listOf(
            screen(R.string.can_title, getString(R.string.settings_hub_can_value), CanActivity::class.java),
            screen(
                R.string.compat_title,
                getString(R.string.settings_hub_compat_value),
                CompatibilityActivity::class.java,
            ),
            screen(R.string.welcome_title, getString(R.string.settings_hub_welcome_value), WelcomeActivity::class.java),
        ),
    )

    private fun trialsValue(): String = trialsSummary(this)
}

/** Résumé des essais (« 12 faits, 1 problème, sur 67 »), aussi sur la tuile Diagnostic. */
internal fun trialsSummary(activity: VeraActivity): String {
    val counts = Trials.counts(TrialStore.results(activity))
    val done = Trials.all.size - (counts[TrialResult.TODO] ?: 0)
    return activity.getString(
        R.string.settings_hub_trials_value,
        done,
        counts[TrialResult.PROBLEM] ?: 0,
        Trials.all.size,
    )
}

/** Internet et mises à jour (v0.58). */
class OnlineSettingsActivity : SettingsGroupActivity() {
    override val titleRes = R.string.settings_tile_online

    override fun columns(): SettingsColumns {
        val preferences = VeraPreferences(this)
        return SettingsColumns(
            R.string.group_online_internet,
            listOf(
                screen(
                    R.string.internet_title,
                    getString(
                        if (preferences.internetAllowed) R.string.internet_tile_on else R.string.internet_tile_off,
                    ),
                    InternetActivity::class.java,
                ),
            ),
            R.string.group_online_update,
            listOf(
                screen(
                    R.string.settings_hub_update,
                    preferences.availableVersion?.let { getString(R.string.settings_hub_update_available, it) }
                        ?: getString(R.string.settings_hub_update_value, BuildConfig.VERSION_NAME),
                    UpdateActivity::class.java,
                ),
            ),
        )
    }
}

/** À propos (v0.58) : guide, nouveautés, tes données, licences. */
class AboutActivity : SettingsGroupActivity() {
    override val titleRes = R.string.settings_tile_about

    override fun columns(): SettingsColumns = SettingsColumns(
        R.string.group_about_help,
        listOf(
            screen(R.string.guide_title, getString(R.string.settings_hub_guide_value), GuideActivity::class.java),
            screen(R.string.whats_new_title, getString(R.string.settings_hub_news_value), WhatsNewActivity::class.java),
        ),
        R.string.group_about_app,
        listOf(
            screen(R.string.data_title, getString(R.string.settings_hub_data_value), DataActivity::class.java),
            screen(
                R.string.licences_title,
                getString(R.string.settings_hub_licences_value),
                LicencesActivity::class.java,
            ),
        ),
    )
}
