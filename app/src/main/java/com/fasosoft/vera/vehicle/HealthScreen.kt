package com.fasosoft.vera.vehicle

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.annotation.DrawableRes
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.assistant.pro.HealthScore
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.followup.FollowUpPlanner
import com.fasosoft.vera.feature.followup.Urgency
import com.fasosoft.vera.feature.obd.VehicleSheet
import com.fasosoft.vera.followup.FollowUpActivity
import com.fasosoft.vera.obd.EngineActivity
import com.fasosoft.vera.service.ObdStatus
import com.fasosoft.vera.service.ObdUiState
import com.fasosoft.vera.ui.Formats
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.stateColor
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.ui.themeFont
import com.fasosoft.vera.ui.views.CarTopView
import com.fasosoft.vera.ui.views.ControlPoint
import com.fasosoft.vera.ui.views.ScoreRingView
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Ce que l'écran « Mon véhicule » (santé) affiche. */
data class HealthUi(
    val vehicleName: String,
    val sheet: VehicleSheet?,
    val followUp: FollowUp,
    val obd: ObdUiState,
    val today: LocalDate,
)

/** Un point de contrôle de la colonne du milieu : icône, libellé, valeur, couleur d'état. */
private data class Check(
    @DrawableRes val icon: Int,
    val label: String,
    val value: String,
    @AttrRes val color: Int,
    /** v0.44 : écran ouvert quand on touche le point de contrôle. */
    val opens: Class<out Activity> = EngineActivity::class.java,
)

/**
 * « Mon véhicule », santé (maquette FasoVehicule) : voiture et points de contrôle, score sur 100
 * (F22), papiers et échéances, fiche technique. Même structure dans les trois thèmes.
 */
class HealthScreen(private val root: View, private val onRow: (SheetField) -> Unit) {
    private val context = root.context

    fun render(ui: HealthUi) {
        val connected = ui.obd.status == ObdStatus.CONNECTED
        val snapshot = ui.obd.snapshot.takeIf { connected } ?: com.fasosoft.vera.feature.obd.ObdSnapshot()
        val report = HealthScore.compute(ui.followUp, snapshot, ui.today)
        root.findViewById<TextView>(R.id.healthVehicleName).text = ui.vehicleName
        root.findViewById<TextView>(R.id.healthName).text =
            listOfNotNull(
                displayName(context, ui.vehicleName, ui.sheet),
                ui.sheet?.modelYear?.toString(),
            ).joinToString(" ")
        root.findViewById<TextView>(R.id.healthPlate).apply {
            text = ui.sheet?.plate.orEmpty()
            visibility = if (ui.sheet?.plate.isNullOrBlank()) View.GONE else View.VISIBLE
        }
        root.findViewById<ScoreRingView>(R.id.healthRing).setScore(report.score, healthColor(report.score))
        root.findViewById<TextView>(R.id.healthScore).text = report.score.toString()
        root.findViewById<TextView>(R.id.healthLabel).setText(healthLabel(report.score))
        val checks = checks(ui, connected)
        root.findViewById<CarTopView>(R.id.healthCar).apply {
            setStyle(solid = true)
            points = carPoints(ui, connected)
        }
        list(root.findViewById(R.id.healthChecks), checks.map { check(it) })
        // v0.44 : cartes touchables : la voiture mène au moteur, les papiers au suivi
        root.findViewById<View>(R.id.healthCar).opens(EngineActivity::class.java)
        (root.findViewById<View>(R.id.healthPapers).parent as View).opens(FollowUpActivity::class.java)
        list(
            root.findViewById(R.id.healthPapers),
            papers(ui).map { (name, value, color) ->
                line(name, value, color, null)
            },
        )
        list(
            root.findViewById(R.id.healthSpecs),
            specs(ui).map {
                line(context.getString(it.key), it.value, R.attr.veraText, it)
            },
        )
    }

    /** Moteur, batterie et codes quand le boîtier répond ; puis les entretiens dont l'échéance est connue. */
    private fun checks(ui: HealthUi, connected: Boolean): List<Check> {
        val engine = engineChecks(ui, connected)
        return engine + taskChecks(ui).take(MAX_CHECKS - engine.size)
    }

    private fun engineChecks(ui: HealthUi, connected: Boolean): List<Check> {
        val readings = ui.obd.snapshot.readings?.takeIf { connected }
        val codes = ui.obd.snapshot.codes?.takeIf { connected }
        val coolant = readings?.coolantC?.let {
            val color = if (it >= HOT_C) R.attr.veraDanger else R.attr.veraPositive
            Check(R.drawable.ic_m_thermometer, context.getString(R.string.health_engine), "$it °C", color)
        }
        val battery = readings?.voltage?.let { v ->
            val running = (readings.rpm ?: 0) > 0
            val ok = v >= if (running) RUNNING_V else STOPPED_V
            val label = context.getString(if (running) R.string.health_battery_on else R.string.health_battery_off)
            Check(
                R.drawable.ic_m_battery,
                label,
                "${Formats.decimal(v)} V",
                if (ok) R.attr.veraPositive else R.attr.veraWarning,
            )
        }
        val faults = codes?.let {
            val value = if (it.isEmpty()) context.getString(R.string.health_codes_none) else it.joinToString()
            Check(
                R.drawable.ic_m_shield,
                context.getString(R.string.health_codes),
                value,
                if (it.isEmpty()) R.attr.veraPositive else R.attr.veraWarning,
            )
        }
        return listOfNotNull(coolant, battery, faults)
    }

    private fun taskChecks(ui: HealthUi): List<Check> = FollowUpPlanner.tasks(ui.followUp, ui.today)
        .filter { it.urgency != Urgency.UNKNOWN }
        .sortedBy { it.remainingKm ?: Int.MAX_VALUE }
        .map { status ->
            val value = status.remainingKm?.let(Formats::km) ?: status.remainingDays?.let { "$it j" }.orEmpty()
            val color = when (status.urgency) {
                Urgency.DUE -> R.attr.veraDanger
                Urgency.SOON -> R.attr.veraWarning
                else -> R.attr.veraPositive
            }
            Check(R.drawable.ic_m_wrench, status.task.name, value, color, FollowUpActivity::class.java)
        }

    /** Points de la voiture : moteur à l'avant, batterie à côté, à la couleur de leur état. */
    private fun carPoints(ui: HealthUi, connected: Boolean): List<ControlPoint> {
        val readings = ui.obd.snapshot.readings?.takeIf { connected }
        val codes = ui.obd.snapshot.codes.orEmpty().takeIf { connected }.orEmpty()
        val engine = when {
            !connected -> R.attr.veraTextMuted
            (readings?.coolantC ?: 0) >= HOT_C -> R.attr.veraDanger
            codes.isNotEmpty() -> R.attr.veraWarning
            else -> R.attr.veraPositiveStrong
        }
        val volts = readings?.voltage
        val battery = when {
            volts == null -> R.attr.veraTextMuted
            volts >= if ((readings.rpm ?: 0) > 0) RUNNING_V else STOPPED_V -> R.attr.veraPositiveStrong
            else -> R.attr.veraWarning
        }
        return listOf(
            ControlPoint(ENGINE_X, ENGINE_Y, ENGINE_R, context.themeColor(engine), ENGINE_HALO),
            ControlPoint(BATTERY_X, BATTERY_Y, BATTERY_R, context.themeColor(battery)),
        )
    }

    /** Assurance, visite technique… : jours restants, couleur selon l'urgence. */
    private fun papers(ui: HealthUi): List<Triple<String, String, Int>> =
        FollowUpPlanner.deadlines(ui.followUp, ui.today).map { status ->
            val days = status.remainingDays
            val value = when {
                days == null -> context.getString(R.string.health_unknown)
                days < 0 -> context.resources.getQuantityString(
                    R.plurals.home_late_days,
                    (-days).toInt(),
                    (-days).toInt(),
                )
                days > MONTH_DAYS -> monthsText(ui.today, status.deadline.dueDate!!)
                else -> context.resources.getQuantityString(R.plurals.home_in_days, days.toInt(), days.toInt())
            }
            val color = when (status.urgency) {
                Urgency.DUE -> R.attr.veraDanger
                Urgency.SOON -> R.attr.veraAccentLight
                Urgency.UNKNOWN -> R.attr.veraTextMuted
                Urgency.OK -> if (days != null && days <= MONTH_DAYS) R.attr.veraAccentLight else R.attr.veraTextSoft
            }
            Triple(status.deadline.name, value, color)
        }

    private fun monthsText(today: LocalDate, due: LocalDate): String {
        val months = ChronoUnit.MONTHS.between(today, due).toInt().coerceAtLeast(1)
        return context.resources.getQuantityString(R.plurals.health_in_months, months, months)
    }

    /** Huile, pneus (saisis) et moteur (carburant lu par l'OBD, cylindrée saisie). */
    private fun specs(ui: HealthUi): List<SheetRow> {
        val sheet = ui.sheet
        val unknown = context.getString(R.string.health_unknown)
        val engine = listOfNotNull(sheet?.displacement, sheet?.fuel?.lowercase()).joinToString(" ").ifEmpty { unknown }
        return listOf(
            SheetRow(SheetField.OIL, R.string.sheet_edit_oil, sheet?.oil ?: unknown, Source.TYPED),
            SheetRow(SheetField.TIRES, R.string.sheet_edit_tires, sheet?.tires ?: unknown, Source.TYPED),
            SheetRow(
                SheetField.DISPLACEMENT,
                R.string.health_engine,
                engine,
                if (sheet?.fuel !=
                    null
                ) {
                    Source.OBD
                } else {
                    Source.TYPED
                },
            ),
            SheetRow(SheetField.PLATE, R.string.sheet_edit_plate, sheet?.plate ?: unknown, Source.TYPED),
        )
    }

    private fun check(check: Check): View {
        val color = context.themeColor(check.color)
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = context.getDrawable(R.drawable.bg_m_rule_top)
            opens(check.opens)
            contentDescription = "${check.label} : ${check.value}"
            addView(
                ImageView(context).apply {
                    setImageResource(check.icon)
                    imageTintList = ColorStateList.valueOf(color)
                },
                LinearLayout.LayoutParams(context.dp(ICON).toInt(), context.dp(ICON).toInt()),
            )
            addView(
                context.text(check.label, R.attr.veraFontBody, R.attr.veraText, LABEL_SP),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart =
                        context.dp(GAP).toInt()
                },
            )
            addView(context.text(check.value, R.attr.veraFontStrong, check.color, VALUE_SP))
            layoutParams =
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(CHECK_HEIGHT).toInt())
        }
    }

    /** Ligne « nom … valeur » des papiers et de la fiche technique ; touchable pour la fiche. */
    private fun line(name: String, value: String, @AttrRes color: Int, row: SheetRow?): View =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = context.getDrawable(if (row != null) R.drawable.bg_m_row else R.drawable.bg_m_rule_bottom)
            addView(
                context.text(name, R.attr.veraFontBody, R.attr.veraText, LABEL_SP),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
            )
            addView(context.text(value, R.attr.veraFontStrong, color, LABEL_SP))
            row?.let { r ->
                val badgeView = TextView(context).apply {
                    textSize = BADGE_SP
                    typeface = context.themeFont(R.attr.veraFontStrong)
                    setPadding(
                        context.dp(BADGE_PAD_H).toInt(),
                        context.dp(BADGE_PAD_V).toInt(),
                        context.dp(BADGE_PAD_H).toInt(),
                        context.dp(BADGE_PAD_V).toInt(),
                    )
                }
                badge(badgeView, r.source, caps = true)
                addView(
                    badgeView,
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    ).apply {
                        marginStart =
                            context.dp(GAP_SMALL).toInt()
                    },
                )
                setOnClickListener { onRow(r.field) }
            }
            layoutParams =
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(LINE_HEIGHT).toInt())
        }

    private companion object {
        const val HOT_C = 105
        const val RUNNING_V = 13.2
        const val STOPPED_V = 12.0
        const val MAX_CHECKS = 5
        const val MONTH_DAYS = 31L
        const val ENGINE_X = 100f
        const val ENGINE_Y = 70f
        const val ENGINE_R = 11f
        const val ENGINE_HALO = 20f
        const val BATTERY_X = 146f
        const val BATTERY_Y = 44f
        const val BATTERY_R = 8f
        const val ICON = 22f
        const val GAP = 12f
        const val GAP_SMALL = 10f
        const val LABEL_SP = 17f
        const val VALUE_SP = 16f
        const val BADGE_SP = 16f
        const val BADGE_PAD_H = 8f
        const val BADGE_PAD_V = 3f
        const val CHECK_HEIGHT = 52f
        const val LINE_HEIGHT = 46f
    }
}

private fun Context.text(value: String, @AttrRes font: Int, @AttrRes color: Int, size: Float) = TextView(this).apply {
    text = value
    textSize = size
    maxLines = 1
    typeface = themeFont(font)
    stateColor(color)
}

private fun list(container: LinearLayout, views: List<View>) {
    container.removeAllViews()
    views.forEach(container::addView)
}

/** v0.44 : la carte ou la ligne ouvre [screen] quand on la touche, avec l'effet d'appui. */
private fun View.opens(screen: Class<out Activity>) {
    isClickable = true
    isFocusable = true
    val ripple = TypedValue()
    context.theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
    foreground = context.getDrawable(ripple.resourceId)
    setOnClickListener { context.startActivity(Intent(context, screen)) }
}
