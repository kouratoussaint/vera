package com.fasosoft.vera.vehicle

import android.os.Bundle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.AirRows
import com.fasosoft.vera.core.support.CanAir
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivityReadingBinding
import com.fasosoft.vera.device.Autoradio
import com.fasosoft.vera.device.CarCan
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.Reading
import com.fasosoft.vera.ui.VeraActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Clim (v0.59, tuile de Voiture) : l'état lu sur le boîtier CAN, en lecture seule (ADR 0029),
 * et l'annonce des changements. Le relevé des codes reste dans Diagnostic (Boîtier CAN).
 */
class AirActivity : VeraActivity() {
    private lateinit var reading: Reading

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityReadingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        reading = Reading(this, binding, DockView.Destination.CAR)
        reading.title(R.string.air_title)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                CarCan.values.collect {
                    render()
                    delay(REFRESH_MS)
                }
            }
        }
    }

    private fun render() {
        reading.clear()
        val state = CanAir.read(CarCan.values.value)
        when {
            !Autoradio.current.available -> reading.paragraph(getString(R.string.can_no_service))
            state == null -> reading.paragraph(getString(R.string.air_nothing))
            else -> AirRows.rows(state).forEach { (name, value) -> reading.row(name, value, R.attr.veraText) }
        }
        val preferences = VeraPreferences(this)
        reading.section(getString(R.string.air_announce_section))
        reading.row(
            getString(R.string.announce_air),
            getString(if (preferences.announceAir) R.string.settings_on else R.string.settings_off),
            if (preferences.announceAir) R.attr.veraPositive else R.attr.veraTextSecondary,
        ).setOnClickListener {
            preferences.announceAir = !preferences.announceAir
            render()
        }
        reading.paragraph(getString(R.string.air_read_only))
    }

    private companion object {
        const val REFRESH_MS = 500L
    }
}
