package com.fasosoft.vera.mobile.screens

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.databinding.ScreenEmptyBinding
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.ui.Tab

/**
 * Écran vide (planche MobileIcones) : avant la première copie des données de Vera, ou quand Vera
 * n'a encore ni plein ni trajet. L'illustration et ce qui s'affichera ici.
 */
internal object EmptyScreen {
    private const val ICON_BOX_DP = 72
    private const val ICON_PADDING_DP = 18

    fun create(inflater: LayoutInflater, parent: ViewGroup, tab: Tab, actions: ScreenActions): View {
        val b = ScreenEmptyBinding.inflate(inflater, parent, false)
        b.header.headerTitle.setText(if (tab == Tab.HOME) R.string.app_name else tab.label)
        LinkViews.header(b.header, actions)
        val waiting = !CopyStore.hasData(parent.context)
        val (title, text) = when (tab) {
            Tab.HOME -> R.string.empty_home_title to R.string.empty_home_text
            Tab.FUEL -> R.string.empty_fuel_title to R.string.empty_fuel_text
            Tab.TRIPS -> R.string.empty_trips_title to R.string.empty_trips_text
            else -> R.string.empty_followup_title to R.string.empty_followup_text
        }
        b.emptyTitle.setText(title)
        b.emptyText.setText(if (waiting && tab != Tab.HOME) R.string.empty_waiting_text else text)
        when (tab) {
            Tab.HOME -> b.emptyImage.setImageResource(R.drawable.ill_car)
            Tab.FUEL -> b.emptyImage.setImageResource(R.drawable.ill_no_fuel)
            Tab.TRIPS -> b.emptyImage.setImageResource(R.drawable.ill_no_trip)
            else -> iconBox(b, tab)
        }
        b.emptyCard.rise(0)
        return b.root
    }

    /** Sans illustration propre : l'icône de l'onglet dans sa pastille, comme la planche des icônes. */
    private fun iconBox(b: ScreenEmptyBinding, tab: Tab) {
        val density = b.root.resources.displayMetrics.density
        val box = (ICON_BOX_DP * density).toInt()
        val padding = (ICON_PADDING_DP * density).toInt()
        b.emptyImage.layoutParams = FrameLayout.LayoutParams(box, box, android.view.Gravity.CENTER)
        b.emptyImage.setBackgroundResource(R.drawable.bg_empty_icon)
        b.emptyImage.setPadding(padding, padding, padding, padding)
        b.emptyImage.setImageResource(tab.icon)
        b.emptyImage.setColorFilter(ContextCompat.getColor(b.root.context, R.color.vm_accent))
    }
}
