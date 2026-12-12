package com.fasosoft.vera.support

import android.app.AlertDialog
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.data.followup.deleteAllPoints
import com.fasosoft.vera.data.followup.pointCount
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.Reading
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.placesLabel
import kotlinx.coroutines.launch

/**
 * « Tes données » (v0.62) : les positions gardées avec les trajets du véhicule actif, le choix en
 * cours, et l'effacement de toutes ces positions (confirmé). [after] redessine l'écran.
 */
internal fun VeraActivity.positionsRow(reading: Reading, after: () -> Unit) {
    val mode = getString(placesLabel(VeraPreferences(this).tripPlaces))
    val row = reading.row(getString(R.string.data_kept_places), getString(R.string.data_kept_places_loading, mode))
    lifecycleScope.launch {
        val count = VeraState.followUp.pointCount()
        row.findViewById<TextView>(R.id.readingRowDetail).text = getString(R.string.data_kept_places_value, mode, count)
        if (count == 0) return@launch
        row.setOnClickListener {
            AlertDialog.Builder(this@positionsRow)
                .setMessage(R.string.data_places_erase_confirm)
                .setPositiveButton(R.string.data_places_erase) { _, _ ->
                    lifecycleScope.launch {
                        VeraState.followUp.deleteAllPoints()
                        DiagnosticLog.info(Area.SUIVI, "Positions des trajets effacées")
                        after()
                    }
                }
                .setNegativeButton(R.string.follow_up_cancel, null)
                .show()
        }
    }
}
