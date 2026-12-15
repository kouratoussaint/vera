package com.fasosoft.vera.mobile.screens

import android.view.View
import android.widget.LinearLayout
import com.fasosoft.vera.core.sync.VehicleLook
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.car.VeraCar
import com.fasosoft.vera.mobile.ui.Field
import java.time.LocalDate

/**
 * Dev Vera Mobile, Vera Mobile 0.16 (planche MobileVoitureVera) : marque, modèle et année de la
 * fenêtre « Ma voiture », gardés par Vera ; grisés si Vera est trop ancienne ([keeps] faux).
 */
internal class CarModelFields(row: LinearLayout, yearRow: LinearLayout, vera: VeraCar, keeps: Boolean) {
    private val make = Field.add(row, R.string.car_make, "", Field.Companion.Kind.TEXT)
    private val model = Field.add(row, R.string.car_model_name, "", Field.Companion.Kind.TEXT)
    private val year = Field.add(yearRow, R.string.car_year, "", Field.Companion.Kind.WHOLE)
    private val all = listOf(make, model, year)

    init {
        val gap = (GAP_DP * row.resources.displayMetrics.density).toInt()
        weigh(make.view, 1f, 0)
        weigh(model.view, MODEL_WEIGHT, gap)
        weigh(year.view, YEAR_WEIGHT, 0)
        yearRow.addView(View(row.context), LinearLayout.LayoutParams(0, 0, 1f))
        make.text = vera.make.orEmpty()
        model.text = vera.model.orEmpty()
        year.text = vera.year?.toString().orEmpty()
        if (!keeps) all.forEach(Field::lock)
    }

    fun onChange(action: () -> Unit) = all.forEach { it.onChange(action) }

    /** Ce qui est saisi, tel que Vera le garderait (texte resserré ; vide ou illisible → rien). */
    fun draft(): VeraCar = VeraCar(
        make = VehicleLook.text(make.text, VehicleLook.MAX_MAKE),
        model = VehicleLook.text(model.text, VehicleLook.MAX_MODEL),
        year = year.text.trim().toIntOrNull()?.let { VehicleLook.year(it, LocalDate.now().year) },
    )

    /** Vrai si tout est acceptable ; sinon l'erreur s'affiche sous le champ fautif. */
    fun check(): Boolean {
        val context = make.view.context
        val long = context.getString(R.string.car_error_long, VehicleLook.MAX_MAKE)
        make.error(long.takeIf { make.text.isNotBlank() && draft().make == null })
        model.error(
            context.getString(R.string.car_error_long, VehicleLook.MAX_MODEL)
                .takeIf { model.text.isNotBlank() && draft().model == null },
        )
        val years = context.getString(R.string.car_error_year, VehicleLook.MIN_YEAR, LocalDate.now().year + 1)
        year.error(years.takeIf { year.text.isNotBlank() && draft().year == null })
        val fresh = draft()
        return (make.text.isBlank() || fresh.make != null) &&
            (model.text.isBlank() || fresh.model != null) &&
            (year.text.isBlank() || fresh.year != null)
    }

    private fun weigh(view: View, weight: Float, start: Int) {
        view.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight)
            .apply { marginStart = start }
    }

    private companion object {
        const val GAP_DP = 8
        const val MODEL_WEIGHT = 1.3f
        const val YEAR_WEIGHT = 0.6f
    }
}
