package com.fasosoft.vera.launcher

import android.view.View
import android.widget.TextView
import com.fasosoft.vera.R
import com.fasosoft.vera.ui.home.CarBoard
import com.fasosoft.vera.ui.home.HomeUi
import com.fasosoft.vera.ui.home.HomeViews
import com.fasosoft.vera.ui.home.carBanner
import com.fasosoft.vera.ui.home.carColor
import com.fasosoft.vera.ui.home.carKey
import com.fasosoft.vera.ui.home.carValue
import com.fasosoft.vera.ui.stateColor

/* v0.49 : bloc Voiture vivant et bandeau voiture du lanceur, dans les trois thèmes. */

private val CAR_ROWS = listOf(R.id.launcherCar1, R.id.launcherCar2, R.id.launcherCar3)

/** Trois lignes au plus, choisies par [CarBoard] ; une ligne sans information est cachée. */
internal fun HomeViews.carLines(home: HomeUi, visible: Boolean) {
    val items = if (visible) CarBoard.items(home, CAR_ROWS.size) else emptyList()
    CAR_ROWS.forEachIndexed { index, id ->
        val row = root.findViewById<View>(id) ?: return@forEachIndexed
        val item = items.getOrNull(index)
        row.visibility = if (item == null) View.GONE else View.VISIBLE
        if (item != null) {
            row.findViewById<TextView>(R.id.launcherCarKey).text = context.carKey(item)
            row.findViewById<TextView>(R.id.launcherCarValue).apply {
                text = context.carValue(item)
                stateColor(carColor(item))
            }
        }
    }
}

/** Bandeau : alerte moteur ou échéance à 7 jours ou moins ; son étiquette dit quel écran ouvrir. */
internal fun HomeViews.carAlert(home: HomeUi) {
    val banner = root.findViewById<TextView>(R.id.launcherCarAlert) ?: return
    val item = CarBoard.banner(home)
    banner.visibility = if (item == null) View.GONE else View.VISIBLE
    banner.tag = item
    if (item != null) banner.text = context.carBanner(item)
}
