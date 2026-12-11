package com.fasosoft.vera.speed

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import androidx.annotation.StringRes
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.databinding.ActivitySpeedSettingsBinding
import com.fasosoft.vera.databinding.ItemSpeedProfileBinding
import com.fasosoft.vera.databinding.ItemStepperBinding
import com.fasosoft.vera.feature.speed.SpeedSettings
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.service.tryAlert
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.VeraActivity
import kotlinx.coroutines.launch

/** Réglages de l'alerte de vitesse : profils, tolérance, délai et rappel (maquette « Réglages de vitesse »). */
class SpeedSettingsActivity : VeraActivity() {
    private lateinit var binding: ActivitySpeedSettingsBinding
    private val profileCards = mutableMapOf<String, ItemSpeedProfileBinding>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySpeedSettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.dock.bind(this, DockView.Destination.CAR)
        // v0.44 : la phrase d'alerte puis le signal en boucle, quelques secondes
        binding.tryAlert.setOnClickListener { VeraService.tryAlert(this) }

        binding.enabled.setOnCheckedChangeListener { _, checked ->
            VeraState.updateSpeedSettings { it.withEnabled(checked) }
        }
        setUpStepper(binding.tolerance, R.string.settings_tolerance) { s, d -> s.withTolerance(s.toleranceKmh + d) }
        setUpStepper(binding.delay, R.string.settings_delay) { s, d -> s.withDelay(s.delaySeconds + d) }
        // v0.38 : rappel de 5 en 5 et de 1 en 1
        setUpStepper(binding.reminder, R.string.settings_reminder) { s, d -> s.withReminder(s.reminderSeconds + d) }
        with(binding.reminder) {
            minus.setText(R.string.step_minus_1)
            plus.setText(R.string.step_plus_1)
            minus5.visibility = View.VISIBLE
            plus5.visibility = View.VISIBLE
            val step = SpeedSettings.REMINDER_STEP_SECONDS
            minus5.contentDescription = getString(R.string.cd_minus_5, getString(R.string.settings_reminder))
            plus5.contentDescription = getString(R.string.cd_plus_5, getString(R.string.settings_reminder))
            minus5.setOnClickListener { VeraState.updateSpeedSettings { it.withReminder(it.reminderSeconds - step) } }
            plus5.setOnClickListener { VeraState.updateSpeedSettings { it.withReminder(it.reminderSeconds + step) } }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                VeraState.speedSettings.collect(::render)
            }
        }
    }

    private fun render(settings: SpeedSettings) {
        binding.enabled.isChecked = settings.enabled
        settings.profiles.forEach { profile ->
            val card = profileCards.getOrPut(profile.id) { createCard(profile.id, profile.name) }
            card.name.text = profile.name
            card.limit.text = profile.limitKmh.toString()
            val active = profile.id == settings.activeProfileId
            card.root.isActivated = active
            card.active.visibility = if (active) View.VISIBLE else View.INVISIBLE
        }
        // v0.21 : −2 km/h = l'alerte part à 48 km/h en ville (limite 50)
        binding.tolerance.value.text = getString(R.string.value_tolerance, signed(settings.toleranceKmh))
        binding.delay.value.text = getString(R.string.value_seconds, settings.delaySeconds)
        binding.reminder.value.text = getString(R.string.value_seconds, settings.reminderSeconds)
        val loops = settings.profiles.joinToString(", ") {
            getString(R.string.speed_loop_profile, it.name, duration(settings.alarmSeconds(it)))
        }
        binding.loopHint.text = getString(R.string.speed_loop_hint, loops, settings.reminderSeconds)
    }

    /** « 45 s », « 1 min », « 1 min 30 ». */
    private fun duration(seconds: Int): String {
        val minutes = seconds / SECONDS_PER_MINUTE
        val rest = seconds % SECONDS_PER_MINUTE
        return when {
            minutes == 0 -> getString(R.string.duration_seconds, rest)
            rest == 0 -> getString(R.string.duration_minutes, minutes)
            else -> getString(R.string.duration_minutes_seconds, minutes, rest)
        }
    }

    private fun createCard(id: String, name: String): ItemSpeedProfileBinding {
        val card = ItemSpeedProfileBinding.inflate(layoutInflater, binding.profiles, false)
        if (profileCards.isNotEmpty()) {
            (card.root.layoutParams as LinearLayout.LayoutParams).marginStart = cardGapPx
        }
        card.root.contentDescription = getString(R.string.cd_activate_profile, name)
        card.root.setOnClickListener { VeraState.updateSpeedSettings { it.withActiveProfile(id) } }
        card.minus.contentDescription = getString(R.string.cd_minus, name)
        card.plus.contentDescription = getString(R.string.cd_plus, name)
        card.minus5.contentDescription = getString(R.string.cd_minus_5, name)
        card.plus5.contentDescription = getString(R.string.cd_plus_5, name)
        card.minus5.setOnClickListener { changeLimit(id, -SpeedSettings.LIMIT_STEP_KMH) }
        card.minus.setOnClickListener { changeLimit(id, -1) }
        card.plus.setOnClickListener { changeLimit(id, 1) }
        card.plus5.setOnClickListener { changeLimit(id, SpeedSettings.LIMIT_STEP_KMH) }
        binding.profiles.addView(card.root)
        return card
    }

    private fun changeLimit(id: String, delta: Int) = VeraState.updateSpeedSettings { settings ->
        val current = settings.profiles.first { it.id == id }.limitKmh
        settings.withLimit(id, current + delta)
    }

    private fun setUpStepper(
        stepper: ItemStepperBinding,
        @StringRes label: Int,
        change: (SpeedSettings, Int) -> SpeedSettings,
    ) {
        val text = getString(label)
        stepper.label.text = text
        stepper.minus.contentDescription = getString(R.string.cd_minus, text)
        stepper.plus.contentDescription = getString(R.string.cd_plus, text)
        stepper.minus.setOnClickListener { VeraState.updateSpeedSettings { change(it, -1) } }
        stepper.plus.setOnClickListener { VeraState.updateSpeedSettings { change(it, 1) } }
    }

    /** « +3 », « 0 », « −2 » avec le vrai signe moins. */
    private fun signed(value: Int): String = when {
        value > 0 -> "+$value"
        value < 0 -> "\u2212${-value}"
        else -> "0"
    }

    private val cardGapPx: Int get() = (CARD_GAP_DP * resources.displayMetrics.density).toInt()

    private companion object {
        const val CARD_GAP_DP = 16
        const val SECONDS_PER_MINUTE = 60
    }
}
