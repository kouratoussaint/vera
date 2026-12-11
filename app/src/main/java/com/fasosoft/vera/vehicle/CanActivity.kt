package com.fasosoft.vera.vehicle

import android.os.Bundle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.CanAir
import com.fasosoft.vera.core.support.CanLog
import com.fasosoft.vera.databinding.ActivityReadingBinding
import com.fasosoft.vera.device.Autoradio
import com.fasosoft.vera.device.CarCan
import com.fasosoft.vera.support.ShareKind
import com.fasosoft.vera.support.chooseAndShare
import com.fasosoft.vera.ui.Reading
import com.fasosoft.vera.ui.VeraActivity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch

/**
 * Boîtier CAN (v0.48) : ce que le boîtier de l'autoradio envoie (clim, portes), en lecture seule.
 * Le relevé des changements, quand on tourne une molette, permet de confirmer les codes de la
 * clim de la voiture ; il s'envoie en PDF ou en texte.
 */
class CanActivity : VeraActivity() {
    private lateinit var reading: Reading

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityReadingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        reading = Reading(this, binding)
        reading.title(R.string.can_title)
        reading.action(R.string.can_send) { chooseAndShare(this, ShareKind.CAN) }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                CarCan.values.combine(CarCan.changes) { values, _ -> values }.conflate().collect {
                    render()
                    delay(REFRESH_MS)
                }
            }
        }
    }

    private fun render() {
        val values = CarCan.values.value
        reading.clear()
        val state = when {
            !Autoradio.current.available -> getString(R.string.can_no_service)
            values.isEmpty() -> getString(R.string.can_nothing)
            else -> getString(R.string.can_received, CarCan.canbusId()?.toString() ?: "?", values.size)
        }
        reading.row(
            getString(R.string.can_title),
            state,
            if (values.isEmpty()) R.attr.veraTextSecondary else R.attr.veraPositive,
        )
        reading.row(
            getString(R.string.can_air),
            CanAir.read(values)?.let(CanAir::sentence) ?: getString(R.string.can_air_unknown),
        )
        reading.section(getString(R.string.can_help))
        resources.getStringArray(R.array.can_help_items).forEach(reading::paragraph)
        reading.section(getString(R.string.can_changes))
        val changes = CarCan.changes.value
        if (changes.isEmpty()) reading.paragraph(getString(R.string.can_no_change))
        changes.asReversed().take(SHOWN).forEach { change ->
            reading.paragraph(
                CanLog.line(change, TIME.format(Instant.ofEpochMilli(change.atMillis).atZone(ZoneId.systemDefault()))),
            )
        }
        if (changes.isNotEmpty()) {
            reading.row(getString(R.string.can_clear), getString(R.string.can_clear_detail)).setOnClickListener {
                CarCan.clearChanges()
            }
        }
    }

    private companion object {
        const val SHOWN = 40
        const val REFRESH_MS = 500L
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
    }
}
