package com.fasosoft.vera.vehicle

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.annotation.StringRes
import androidx.core.graphics.ColorUtils
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.followup.Odometer
import com.fasosoft.vera.feature.obd.VehicleSheet
import com.fasosoft.vera.service.ObdStatus
import com.fasosoft.vera.ui.Formats
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.panel
import com.fasosoft.vera.ui.showKmWithMiles
import com.fasosoft.vera.ui.themeBoolean
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.ui.views.CarTopView
import com.fasosoft.vera.ui.views.ControlPoint
import com.fasosoft.vera.ui.views.Glow
import com.fasosoft.vera.ui.views.GlowDrawable

/** Provenance d'une information de la fiche, montrée par une pastille. */
enum class Source { OBD, VIN, TO_CONFIRM, TYPED }

/** Une ligne de la fiche : ce qu'on touche pour la corriger ([field]). */
data class SheetRow(
    val field: SheetField,
    @StringRes val key: Int,
    val value: String,
    val source: Source,
    /** v0.45 : kilométrage du compteur, affiché aussi en miles. */
    val km: Int? = null,
)

/** Champs de la fiche que le conducteur peut corriger ou compléter. */
enum class SheetField { VIN, MAKE, YEAR, FUEL, PROTOCOL, SENSORS, ODOMETER, TANK, PLATE, DISPLACEMENT, OIL, TIRES }

/** Ce que l'écran « Mon véhicule » (fiche) affiche. */
data class SheetUi(
    val vehicleName: String,
    val sheet: VehicleSheet?,
    val odometer: Odometer,
    val obd: ObdStatus,
    val reading: Boolean,
    val readSeconds: Int?,
    val boxChosen: Boolean,
)

/**
 * « Mon véhicule », fiche lue par l'OBD (maquette AuroreVehicule) : bandeau du boîtier, voiture
 * vue de dessus, « Ce que Vera a trouvé » avec la provenance de chaque ligne.
 */
class VehicleSheetScreen(private val root: View, private val onRow: (SheetField) -> Unit) {
    private val context = root.context

    init {
        // Halo de la maquette Aurore derrière la voiture : ellipse 520 × 420 à 24 % 52 %
        val glow = context.themeColor(R.attr.veraGlow1)
        if (Color.alpha(glow) > 0) {
            root.background = GlowDrawable(
                context.themeColor(R.attr.veraBackground),
                listOf(Glow(GLOW_X, GLOW_Y, context.dp(GLOW_RX), context.dp(GLOW_RY), glow)),
            )
        }
    }

    fun render(ui: SheetUi) {
        banner(ui)
        val done = listOf(ui.boxChosen, ui.sheet != null, ui.odometer.readingKm != null && ui.sheet?.tankLiters != null)
            .count { it }
        listOf(R.id.step1, R.id.step2, R.id.step3).forEachIndexed { index, id ->
            root.findViewById<View>(id).backgroundTintList =
                ColorStateList.valueOf(context.themeColor(if (index < done) R.attr.veraAccent else R.attr.veraTrack))
        }
        root.findViewById<TextView>(R.id.stepCount).text = context.getString(R.string.sheet_steps, done)
        root.findViewById<CarTopView>(R.id.sheetCar).points = listOf(
            ControlPoint(
                OBD_X,
                OBD_Y,
                OBD_R,
                context.themeColor(
                    if (ui.obd ==
                        ObdStatus.CONNECTED
                    ) {
                        R.attr.veraAccent
                    } else {
                        R.attr.veraTextMuted
                    },
                ),
                OBD_HALO,
            ),
        )
        root.findViewById<TextView>(R.id.sheetName).text = displayName(context, ui.vehicleName, ui.sheet)
        root.findViewById<TextView>(R.id.sheetSummary).text =
            listOfNotNull(ui.sheet?.modelYear?.toString(), ui.sheet?.fuel, ui.sheet?.displacement).joinToString(" · ")
        rows(root.findViewById(R.id.sheetRows), sheetRows(context, ui), onRow)
    }

    private fun banner(ui: SheetUi) {
        val (text, ok) = when {
            ui.reading -> context.getString(R.string.sheet_banner_reading) to true
            ui.obd == ObdStatus.CONNECTED && ui.readSeconds != null ->
                context.getString(R.string.sheet_banner_read, ui.readSeconds) to true
            ui.obd == ObdStatus.CONNECTED -> context.getString(R.string.sheet_banner_connected) to true
            else -> context.getString(R.string.sheet_banner_offline) to false
        }
        val color = context.themeColor(if (ok) R.attr.veraPositiveStrong else R.attr.veraWarning)
        // v0.25, de jour (P1) : bandeau plein de la couleur de l'état, texte et icône blancs
        val solid = context.themeBoolean(R.attr.veraPleinSoleil)
        root.findViewById<View>(R.id.sheetBanner).background = if (solid) {
            context.panel(color, context.dp(BANNER_RADIUS))
        } else {
            context.panel(
                ColorUtils.setAlphaComponent(color, BANNER_FILL),
                context.dp(BANNER_RADIUS),
                ColorUtils.setAlphaComponent(color, BANNER_STROKE),
            )
        }
        val ink = if (solid) Color.WHITE else color
        root.findViewById<ImageView>(R.id.sheetBannerIcon).apply {
            setImageResource(if (ok) R.drawable.ic_m_check else R.drawable.ic_m_alert)
            imageTintList = ColorStateList.valueOf(ink)
        }
        root.findViewById<TextView>(R.id.sheetBannerText).apply {
            this.text = text
            setTextColor(ink)
        }
    }

    private companion object {
        const val OBD_X = 100f
        const val OBD_Y = 74f
        const val OBD_R = 9f
        const val OBD_HALO = 18f
        const val BANNER_FILL = 31
        const val BANNER_STROKE = 89
        const val BANNER_RADIUS = 20f
    }
}

/** Lignes de « Ce que Vera a trouvé », dans l'ordre de la maquette. */
fun sheetRows(context: Context, ui: SheetUi): List<SheetRow> = identityRows(context, ui.sheet) + usageRows(context, ui)

/** Ce que l'OBD et le VIN apprennent : VIN, constructeur, année, carburant, protocole, capteurs. */
private fun identityRows(context: Context, sheet: VehicleSheet?): List<SheetRow> {
    val unknown = context.getString(R.string.sheet_unknown)
    val make = sheet?.make?.let { m ->
        sheet.country?.let { context.getString(R.string.sheet_make_country, m, it) } ?: m
    }
    val sensors = sheet?.supportedPids?.size?.takeIf { it > 0 }
    fun row(field: SheetField, key: Int, value: String?, source: Source) =
        SheetRow(field, key, value ?: unknown, if (value != null) source else Source.TO_CONFIRM)
    return listOf(
        row(SheetField.VIN, R.string.sheet_vin, sheet?.vin?.let(::maskVin), Source.OBD),
        row(SheetField.MAKE, R.string.sheet_make, make, Source.VIN),
        row(SheetField.YEAR, R.string.sheet_year, sheet?.modelYear?.toString(), Source.VIN),
        row(SheetField.FUEL, R.string.sheet_fuel, sheet?.fuel, Source.OBD),
        row(SheetField.PROTOCOL, R.string.sheet_protocol, sheet?.protocol, Source.OBD),
        row(
            SheetField.SENSORS,
            R.string.sheet_sensors,
            sensors?.let {
                context.getString(R.string.sheet_sensors_value, it)
            },
            Source.OBD,
        ),
    )
}

/** Ce que le conducteur confirme : kilométrage (sauf s'il vient de l'OBD) et réservoir. */
private fun usageRows(context: Context, ui: SheetUi): List<SheetRow> {
    val unknown = context.getString(R.string.sheet_unknown)
    val km = ui.odometer.estimateKm
    val kmSource = when {
        km == null -> Source.TO_CONFIRM
        ui.sheet?.odometerFromObd == true -> Source.OBD
        else -> Source.TYPED
    }
    val tank = ui.sheet?.tankLiters
    return listOf(
        SheetRow(SheetField.ODOMETER, R.string.sheet_odometer, km?.let(Formats::km) ?: unknown, kmSource, km),
        SheetRow(
            SheetField.TANK,
            R.string.sheet_tank,
            tank?.let { context.getString(R.string.sheet_tank_value, it) } ?: unknown,
            if (tank != null) Source.TYPED else Source.TO_CONFIRM,
        ),
    )
}

/** Remplit un tableau de lignes (fiche ou santé) avec leur pastille de provenance. */
fun rows(container: LinearLayout, rows: List<SheetRow>, onRow: (SheetField) -> Unit) {
    container.removeAllViews()
    val inflater = LayoutInflater.from(container.context)
    rows.forEach { row ->
        val view = inflater.inflate(R.layout.item_sheet_row, container, false)
        view.findViewById<TextView>(R.id.rowKey).setText(row.key)
        view.findViewById<TextView>(R.id.rowValue).apply {
            text = row.value
            row.km?.let { showKmWithMiles(row.value, it) }
        }
        badge(view.findViewById(R.id.rowBadge), row.source, caps = false)
        view.setOnClickListener { onRow(row.field) }
        container.addView(view)
    }
}

/** Pastille de provenance : OBD (couleur d'action), VIN (seconde couleur), à confirmer, saisi. */
fun badge(view: TextView, source: Source, caps: Boolean) {
    val context = view.context
    val (label, color) = when (source) {
        Source.OBD -> R.string.badge_obd to R.attr.veraAccent
        Source.VIN -> R.string.badge_vin to R.attr.veraAccent2
        Source.TO_CONFIRM -> R.string.badge_confirm to R.attr.veraWarning
        Source.TYPED -> (if (caps) R.string.badge_typed_caps else R.string.badge_typed) to R.attr.veraTextSoft
    }
    val tint = context.themeColor(color)
    view.setText(label)
    view.setTextColor(tint)
    view.background =
        context.panel(
            ColorUtils.setAlphaComponent(tint, BADGE_ALPHA),
            context.dp(if (caps) BADGE_RADIUS_SMALL else BADGE_RADIUS),
        )
}

/** « Toyota Corolla » : le constructeur devant le nom choisi, s'il n'y est pas déjà. */
fun displayName(context: Context, name: String, sheet: VehicleSheet?): String {
    val make = sheet?.make
    return when {
        name.isBlank() && make == null -> context.getString(R.string.sheet_no_vehicle_name)
        make == null || name.contains(make, ignoreCase = true) -> name
        else -> "$make $name"
    }
}

/** VIN masqué au milieu, comme sur la maquette : « JTDBR32E•••••3456 ». */
fun maskVin(vin: String): String = if (vin.length <=
    VIN_SHOWN_START + VIN_SHOWN_END
) {
    vin
} else {
    vin.take(VIN_SHOWN_START) + "•".repeat(VIN_MASKED) +
        vin.takeLast(VIN_SHOWN_END)
}

@AttrRes
fun healthColor(score: Int): Int = when {
    score >= VERY_GOOD -> R.attr.veraPositiveStrong
    score >= GOOD -> R.attr.veraPositive
    score >= WATCH -> R.attr.veraWarning
    else -> R.attr.veraDanger
}

fun healthLabel(score: Int): Int = when {
    score >= VERY_GOOD -> R.string.health_very_good
    score >= GOOD -> R.string.health_good
    score >= WATCH -> R.string.health_watch
    else -> R.string.health_repair
}

private const val BADGE_ALPHA = 41
private const val BADGE_RADIUS = 15f
private const val BADGE_RADIUS_SMALL = 6f
private const val VIN_SHOWN_START = 8
private const val VIN_SHOWN_END = 4
private const val VIN_MASKED = 5
private const val VERY_GOOD = 85
private const val GOOD = 70
private const val WATCH = 50

private const val GLOW_X = 0.24f
private const val GLOW_Y = 0.52f
private const val GLOW_RX = 520f
private const val GLOW_RY = 420f
