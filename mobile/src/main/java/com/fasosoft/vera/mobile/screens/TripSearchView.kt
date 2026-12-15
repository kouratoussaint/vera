package com.fasosoft.vera.mobile.screens

import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import com.fasosoft.vera.core.sync.TripData
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.Carnet
import com.fasosoft.vera.mobile.data.TripBook
import com.fasosoft.vera.mobile.data.TripFilter
import com.fasosoft.vera.mobile.data.TripSearch
import com.fasosoft.vera.mobile.data.Words
import com.fasosoft.vera.mobile.databinding.ItemSearchSummaryBinding
import com.fasosoft.vera.mobile.databinding.ScreenTripsBinding
import com.fasosoft.vera.mobile.sound.Sound
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Dev Vera Mobile, Vera Mobile 0.19 (planche MobileRechercheHistorique) : chercher dans tout le
 * carnet ([TripSearch]). Dès qu'il y a un mot ou une pastille, la carte du mois et le carnet laissent
 * la place aux trajets trouvés, avec leur total, rangés par jour ; tout effacé, le carnet revient.
 */
internal class TripSearchView(
    private val b: ScreenTripsBinding,
    private val inflater: LayoutInflater,
    private val trips: List<TripData>,
    private val actions: ScreenActions,
) {
    private val filters = mutableSetOf<TripFilter>()
    private val today = LocalDate.now()

    fun attach() {
        TripFilter.entries.forEach { filter ->
            val chip = inflater.inflate(R.layout.item_car_chip, b.searchChips, false) as TextView
            chip.setText(LABELS.getValue(filter))
            chip.layoutParams.height = (CHIP_DP * b.root.resources.displayMetrics.density).toInt()
            chip.setOnClickListener {
                actions.play(Sound.TAP)
                if (!filters.add(filter)) filters.remove(filter)
                chip.isSelected = filter in filters
                show()
            }
            b.searchChips.addView(chip)
        }
        b.searchInput.doAfterTextChanged { show() }
        b.searchClear.setOnClickListener {
            actions.play(Sound.TAP)
            b.searchInput.setText("")
        }
    }

    private fun show() {
        val query = b.searchInput.text.toString()
        b.searchClear.visibility = if (query.isEmpty()) View.GONE else View.VISIBLE
        val active = query.isNotBlank() || filters.isNotEmpty()
        listOf(b.weekCard, b.levels, b.carnet).forEach { it.visibility = if (active) View.GONE else View.VISIBLE }
        b.searchResults.visibility = if (active) View.VISIBLE else View.GONE
        b.searchResults.removeAllViews()
        if (active) results(TripSearch.find(trips, query, filters, today))
    }

    private fun results(found: List<TripData>) {
        val context = b.root.context
        val summary = ItemSearchSummaryBinding.inflate(inflater, b.searchResults, true)
        summary.foundCount.text = if (found.isEmpty()) {
            context.getString(R.string.search_none)
        } else {
            context.resources.getQuantityString(R.plurals.search_found, found.size, found.size)
        }
        val km = Words.thousands(found.sumOf { it.km }.roundToInt())
        summary.foundKm.text = context.getString(R.string.unit_km_value, km)
        val score =
            found.mapNotNull { it.score }.takeIf { it.isNotEmpty() }?.average()?.let { Words.decimal(it) } ?: "—"
        summary.foundDetail.text =
            context.getString(R.string.search_totals, TripBook.duration(found.sumOf { it.minutes }), score)
        summary.root.contentDescription = "${summary.foundCount.text}, $km kilomètres, ${summary.foundDetail.text}"
        if (found.isEmpty()) return
        val card = inflater.inflate(R.layout.item_info_card, b.searchResults, false) as LinearLayout
        Carnet.days(found).forEach { day ->
            val title = inflater.inflate(R.layout.item_sheet_label, card, false) as TextView
            title.text = Carnet.title(day, today)
            card.addView(title)
            day.trips.forEach { TripsScreen.trip(card, inflater, it, depth = 0) }
        }
        b.searchResults.addView(card)
    }

    private companion object {
        const val CHIP_DP = 44
        val LABELS = mapOf(
            TripFilter.LONG to R.string.search_long,
            TripFilter.LOW to R.string.search_low,
            TripFilter.EVENING to R.string.search_evening,
            TripFilter.MONTH to R.string.search_month,
        )
    }
}
