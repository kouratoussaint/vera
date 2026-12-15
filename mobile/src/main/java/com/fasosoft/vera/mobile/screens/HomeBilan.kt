package com.fasosoft.vera.mobile.screens

import android.view.View
import com.fasosoft.vera.core.sync.PhoneCopy
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.MonthReports
import com.fasosoft.vera.mobile.data.Words
import com.fasosoft.vera.mobile.databinding.ViewHomeBilanBinding
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Icons
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Dev Vera Mobile, Vera Mobile 0.18 (planche MobileBilanExport) : carte « Bilan de décembre » de
 * l'accueil (km et trajets, L/100, dépense du mois) ; la toucher ouvre [BilanSheet]. Cachée tant que
 * le mois n'a ni trajet ni plein.
 */
internal object HomeBilan {
    private val MONTH = DateTimeFormatter.ofPattern("LLLL", Locale.FRENCH)

    fun fill(b: ViewHomeBilanBinding, copy: PhoneCopy, actions: ScreenActions) {
        val context = b.root.context
        val today = LocalDate.now()
        val now = MonthReports.of(today, SyncRead.trips(copy), SyncRead.fills(copy), emptyList()).now
        if (now.trips == 0 && now.fills == 0) {
            b.root.visibility = View.GONE
            return
        }
        b.root.visibility = View.VISIBLE
        val month = MONTH.format(today)
        b.bilanTitle.text = context.getString(R.string.bilan_home_title, month)
        Icons.lead(b.bilanTitle, R.drawable.ic_vm_clock)
        val km = Words.thousands(now.km.roundToInt())
        val trips = context.resources.getQuantityString(R.plurals.export_trips_count, now.trips, now.trips)
        val per100 = now.per100?.let { Words.decimal(it) } ?: "—"
        val amount = Words.thousands(now.amount)
        b.bilanKm.text = context.getString(R.string.unit_km_value, km)
        b.bilanTrips.text = trips
        b.bilanPer100.text = per100
        b.bilanPer100Unit.text = "L/100"
        b.bilanAmount.text = amount
        b.bilanAmountUnit.setText(R.string.fuel_unit_money)
        b.root.contentDescription = context.getString(R.string.bilan_home_spoken, month, km, trips, per100, amount)
        b.root.setOnClickListener {
            actions.play(Sound.TAP)
            BilanSheet.show(context, actions)
        }
    }
}
