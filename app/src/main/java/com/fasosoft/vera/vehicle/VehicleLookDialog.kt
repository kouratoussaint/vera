package com.fasosoft.vera.vehicle

import android.app.AlertDialog
import android.content.Context
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.fasosoft.vera.R
import com.fasosoft.vera.core.sync.VehicleLook
import com.fasosoft.vera.databinding.DialogVehicleLookBinding
import com.fasosoft.vera.feature.followup.GarageVehicle
import com.fasosoft.vera.feature.followup.VehicleDescription
import com.fasosoft.vera.feature.followup.description
import com.fasosoft.vera.feature.followup.withDescription
import com.fasosoft.vera.ui.TypingGuard
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.ui.themeFont
import java.time.LocalDate

/**
 * v0.78 (demande 2 de « Dev Vera Mobile ») : marque, modèle, année, carrosserie et couleur d'un
 * véhicule, dans Véhicules et conducteurs. Facultatifs ; Vera Mobile dessine la voiture d'après eux.
 * Pas de saisie en roulant ([TypingGuard]).
 */
internal object VehicleLookDialog {
    private const val CHIP_HEIGHT = 48f
    private const val CHIP_PADDING = 18f
    private const val CHIP_GAP = 10f
    private const val CHIP_SP = 16f

    fun show(activity: VeraActivity, vehicle: GarageVehicle) {
        val view = DialogVehicleLookBinding.inflate(activity.layoutInflater)
        val current = vehicle.description
        view.lookMake.setText(current.make.orEmpty())
        view.lookModel.setText(current.model.orEmpty())
        view.lookYear.setText(current.year?.toString().orEmpty())
        var body = current.body
        var color = current.color
        chips(
            view.lookBodies,
            labels(activity, R.array.look_bodies, VehicleLook.BODIES, R.string.look_body_auto),
            body,
        ) {
            body = it
        }
        chips(
            view.lookColors,
            labels(activity, R.array.look_colors, VehicleLook.COLORS, R.string.look_color_none),
            color,
        ) {
            color = it
        }
        val builder = AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.look_title, vehicle.name))
            .setView(view.root)
            .setPositiveButton(R.string.follow_up_save) { _, _ ->
                val typedYear = view.lookYear.text.toString().trim().toIntOrNull()
                val year = VehicleLook.year(typedYear, LocalDate.now().year)
                if (typedYear != null && year == null) {
                    Toast.makeText(
                        activity,
                        activity.getString(R.string.look_year_bad, LocalDate.now().year + 1),
                        Toast.LENGTH_LONG,
                    ).show()
                }
                val description = VehicleDescription(
                    VehicleLook.text(view.lookMake.text.toString(), VehicleLook.MAX_MAKE),
                    VehicleLook.text(view.lookModel.text.toString(), VehicleLook.MAX_MODEL),
                    year,
                    body,
                    color,
                )
                Garages.update { it.withDescription(vehicle.id, description) }
            }
            .setNegativeButton(R.string.follow_up_cancel, null)
        TypingGuard.show(activity, builder)
    }

    /** « Toyota Corolla LE 2014 · Berline · Blanc » ; vide si rien n'est donné. */
    fun summary(context: Context, vehicle: GarageVehicle): String {
        val name = listOfNotNull(vehicle.make, vehicle.model, vehicle.year?.toString()).joinToString(" ")
        val body = vehicle.body?.let { label(context, R.array.look_bodies, VehicleLook.BODIES, it) }
        val color = vehicle.color?.let { label(context, R.array.look_colors, VehicleLook.COLORS, it) }
        return listOfNotNull(name.ifEmpty { null }, body, color).joinToString(" · ")
    }

    private fun label(context: Context, array: Int, keys: List<String>, key: String): String? =
        context.resources.getStringArray(array).getOrNull(keys.indexOf(key))

    /** null d'abord (« D'après le modèle » / « Non précisée »), puis chaque valeur avec son mot. */
    private fun labels(context: Context, array: Int, keys: List<String>, none: Int): List<Pair<String?, String>> =
        listOf<Pair<String?, String>>(null to context.getString(none)) +
            keys.zip(context.resources.getStringArray(array))

    private fun chips(
        row: LinearLayout,
        options: List<Pair<String?, String>>,
        selected: String?,
        pick: (String?) -> Unit,
    ) {
        val context = row.context
        row.removeAllViews()
        options.forEach { (key, text) ->
            val on = key == selected
            row.addView(
                TextView(context).apply {
                    this.text = text
                    gravity = Gravity.CENTER
                    textSize = CHIP_SP
                    typeface = context.themeFont(R.attr.veraFontMedium)
                    val pad = context.dp(CHIP_PADDING).toInt()
                    setPadding(pad, 0, pad, 0)
                    setTextColor(context.themeColor(if (on) R.attr.veraOnAccent else R.attr.veraTextSoft))
                    background = context.getDrawable(if (on) R.drawable.bg_l_filter_on else R.drawable.bg_l_filter)
                    isSelected = on
                    setOnClickListener {
                        pick(key)
                        chips(row, options, key, pick)
                    }
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        context.dp(CHIP_HEIGHT).toInt(),
                    ).apply { if (row.childCount > 0) marginStart = context.dp(CHIP_GAP).toInt() }
                },
            )
        }
    }
}
