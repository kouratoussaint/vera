package com.fasosoft.vera.mobile.screens

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.databinding.ItemDeadlineBinding
import com.fasosoft.vera.mobile.databinding.ScreenHomeBinding
import com.fasosoft.vera.mobile.motion.breathe
import com.fasosoft.vera.mobile.motion.countUp
import com.fasosoft.vera.mobile.motion.driveIn
import com.fasosoft.vera.mobile.motion.growX
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Formats
import com.fasosoft.vera.mobile.ui.Tab
import java.time.LocalTime

/**
 * Accueil (maquettes MobileAccueil et MobileAnime) : compteur qui défile, voiture qui entre puis
 * flotte, cartes en cascade, jauge et anneau qui se remplissent, prochaines échéances. Les chiffres
 * restent d'exemple jusqu'au lot M1 ; l'état de la liaison, lui, est vrai (maquette MobileHorsPortee).
 */
internal object HomeScreen {
    fun create(inflater: LayoutInflater, parent: ViewGroup, actions: ScreenActions): View {
        val b = ScreenHomeBinding.inflate(inflater, parent, false)
        val context = parent.context
        b.header.headerTitle.setText(R.string.app_name)
        b.header.headerDot.breathe()
        val greeting = if (LocalTime.now().hour <
            SampleHome.EVENING_HOUR
        ) {
            R.string.greeting_morning
        } else {
            R.string.greeting_evening
        }
        b.vehicle.text = context.getString(R.string.home_vehicle, context.getString(greeting))
        b.odometer.countUp(SampleHome.ODOMETER_KM, Formats::thousands)
        b.miles.countUp(Formats.miles(SampleHome.ODOMETER_KM)) {
            context.getString(R.string.unit_miles, Formats.thousands(it))
        }
        b.car.driveIn()
        listOf(b.cardFuel, b.cardHealth, b.cardTrip, b.cardCodes, b.cardDeadlines).forEachIndexed { i, card ->
            card.rise(i)
        }
        b.fuelGauge.growX()
        b.healthRing.show(SampleHome.HEALTH)
        SampleHome.deadlines.forEach { deadline ->
            val row = ItemDeadlineBinding.inflate(inflater, b.deadlines, true)
            row.deadlineIcon.setImageResource(deadline.icon)
            row.deadlineName.setText(deadline.name)
            row.deadlineValue.setText(deadline.value)
            val color = if (deadline.soon) R.color.vm_warning else R.color.vm_text_soft
            row.deadlineValue.setTextColor(ContextCompat.getColor(context, color))
        }
        actions.link.observe { state, fresh ->
            LinkViews.chip(b.header, state)
            LinkViews.banner(b.banner, b.content, state, actions)
            if (fresh) LinkViews.react(b.banner.root, state, actions)
        }
        b.seeAll.setOnClickListener {
            actions.play(Sound.TAP)
            actions.go(Tab.FOLLOWUP)
        }
        return b.root
    }
}
