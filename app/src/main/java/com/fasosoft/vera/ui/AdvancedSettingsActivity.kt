package com.fasosoft.vera.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import com.fasosoft.vera.BuildConfig
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.TrialResult
import com.fasosoft.vera.core.support.Trials
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivitySettingsBinding
import com.fasosoft.vera.databinding.ItemSettingsEntryBinding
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

/** Une ligne : un écran à ouvrir, ou un réglage oui / non quand [toggle] n'est pas nul. */
private class SettingsEntry(val title: Int, val value: String, val toggle: Boolean? = null, val onClick: () -> Unit)

/**
 * Réglages avancés (v0.43, ouverts par « Avancé » sous les six tuiles des Réglages) : mode
 * conduite, écran de veille, assistant de compatibilité, démarrage guidé, journal, essais, mise
 * à jour ; v0.45 : tes données, quoi de neuf, licences.
 */
class AdvancedSettingsActivity : VeraActivity() {
    private lateinit var binding: ActivitySettingsBinding
    private lateinit var preferences: VeraPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        preferences = VeraPreferences(this)
        binding.dock.bind(this, DockView.Destination.SETTINGS)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        fill(binding.left, drivingEntries())
        fill(binding.right, appEntries())
    }

    /** Colonne de gauche : la conduite. */
    private fun drivingEntries(): List<SettingsEntry> {
        val driving = when (preferences.drivingMode) {
            true -> R.string.settings_hub_driving_on
            false -> R.string.settings_hub_driving_off
        }
        val clock = when (preferences.screenSaver) {
            true -> R.string.settings_hub_clock_on
            false -> R.string.settings_hub_clock_off
        }
        return listOf(
            SettingsEntry(R.string.settings_hub_driving, getString(driving), toggle = preferences.drivingMode) {
                preferences.drivingMode = !preferences.drivingMode
                render()
            },
            SettingsEntry(R.string.settings_hub_clock, getString(clock), toggle = preferences.screenSaver) {
                preferences.screenSaver = !preferences.screenSaver
                render()
            },
            screen(
                R.string.compat_title,
                getString(R.string.settings_hub_compat_value),
                CompatibilityActivity::class.java,
            ),
            // v0.48 : boîtier CAN (clim, portes), en lecture seule
            screen(R.string.can_title, getString(R.string.settings_hub_can_value), CanActivity::class.java),
            // v0.45 : le démarrage guidé, à refaire quand on veut
            screen(R.string.welcome_title, getString(R.string.settings_hub_welcome_value), WelcomeActivity::class.java),
        )
    }

    /** Colonne de droite : diagnostic et mises à jour. */
    private fun appEntries(): List<SettingsEntry> = listOf(
        screen(R.string.settings_hub_log, getString(R.string.settings_hub_log_value), DiagnosticActivity::class.java),
        // v0.40 : les essais avant la v1.0
        screen(R.string.settings_hub_trials, trialsValue(), TrialsActivity::class.java),
        screen(
            R.string.settings_hub_update,
            // v0.46 : la version trouvée par internet, s'il y en a une
            VeraPreferences(this).availableVersion
                ?.let { getString(R.string.settings_hub_update_available, it) }
                ?: getString(R.string.settings_hub_update_value, BuildConfig.VERSION_NAME),
            UpdateActivity::class.java,
        ),
        // v0.45 : confiance
        // v0.46 : le guide d'une page
        screen(R.string.guide_title, getString(R.string.settings_hub_guide_value), GuideActivity::class.java),
        screen(R.string.data_title, getString(R.string.settings_hub_data_value), DataActivity::class.java),
        // v0.46 : internet, coupé par défaut
        screen(
            R.string.internet_title,
            getString(
                if (VeraPreferences(this).internetAllowed) R.string.internet_tile_on else R.string.internet_tile_off,
            ),
            InternetActivity::class.java,
        ),
        screen(R.string.whats_new_title, getString(R.string.settings_hub_news_value), WhatsNewActivity::class.java),
        screen(R.string.licences_title, getString(R.string.settings_hub_licences_value), LicencesActivity::class.java),
    )

    private fun trialsValue(): String {
        val counts = Trials.counts(TrialStore.results(this))
        val done = Trials.all.size - (counts[TrialResult.TODO] ?: 0)
        return getString(R.string.settings_hub_trials_value, done, counts[TrialResult.PROBLEM] ?: 0, Trials.all.size)
    }

    private fun screen(title: Int, value: String, target: Class<*>) =
        SettingsEntry(title, value) { startActivity(Intent(this, target)) }

    private fun fill(column: LinearLayout, entries: List<SettingsEntry>) {
        column.removeAllViews()
        entries.forEach { entry ->
            val row = ItemSettingsEntryBinding.inflate(layoutInflater, column, false)
            row.title.setText(entry.title)
            row.value.text = entry.value
            row.root.contentDescription = "${getString(entry.title)}, ${entry.value}"
            row.root.setOnClickListener { entry.onClick() }
            // Un réglage oui / non montre un interrupteur ; un écran, « Ouvrir »
            row.open.visibility = if (entry.toggle == null) View.VISIBLE else View.GONE
            row.toggle.visibility = if (entry.toggle == null) View.GONE else View.VISIBLE
            entry.toggle?.let { on ->
                row.toggle.isChecked = on
                row.toggle.onChange = { entry.onClick() }
            }
            Motion.pressable(row.root)
            column.addView(row.root)
        }
    }
}
