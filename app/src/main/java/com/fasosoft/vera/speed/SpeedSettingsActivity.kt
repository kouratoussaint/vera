package com.fasosoft.vera.speed

import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.databinding.ActivitySpeedSettingsBinding
import com.fasosoft.vera.databinding.ItemSpeedProfileBinding
import com.fasosoft.vera.databinding.ItemStepperBinding
import com.fasosoft.vera.feature.speed.SpeedSettings
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.listening.VoiceKeys
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.NavRail
import kotlinx.coroutines.launch

/** Réglages de l'alerte de vitesse : profils, tolérance, délai et rappel (maquette « Réglages de vitesse »). */
class SpeedSettingsActivity : ComponentActivity() {
    private lateinit var binding: ActivitySpeedSettingsBinding
    private val profileCards = mutableMapOf<String, ItemSpeedProfileBinding>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySpeedSettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        NavRail.bind(this, binding.rail, NavRail.Destination.SPEED)

        binding.enabled.setOnCheckedChangeListener { _, checked ->
            VeraState.updateSpeedSettings { it.withEnabled(checked) }
        }
        setUpStepper(binding.tolerance, R.string.settings_tolerance) { s, d -> s.withTolerance(s.toleranceKmh + d) }
        setUpStepper(binding.delay, R.string.settings_delay) { s, d -> s.withDelay(s.delaySeconds + d) }
        setUpStepper(binding.reminder, R.string.settings_reminder) { s, d ->
            s.withReminder(s.reminderSeconds + d * SpeedSettings.REMINDER_STEP_SECONDS)
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                VeraState.speedSettings.collect(::render)
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (VoiceKeys.isVoiceKey(keyCode)) {
            ListeningActivity.open(this)
            return true
        }
        return super.onKeyDown(keyCode, event)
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
        binding.tolerance.value.text = getString(R.string.value_tolerance, settings.toleranceKmh)
        binding.delay.value.text = getString(R.string.value_seconds, settings.delaySeconds)
        binding.reminder.value.text = getString(R.string.value_seconds, settings.reminderSeconds)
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
        card.minus.setOnClickListener { changeLimit(id, -SpeedSettings.LIMIT_STEP_KMH) }
        card.plus.setOnClickListener { changeLimit(id, SpeedSettings.LIMIT_STEP_KMH) }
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

    private val cardGapPx: Int get() = (CARD_GAP_DP * resources.displayMetrics.density).toInt()

    private companion object {
        const val CARD_GAP_DP = 16
    }
}
