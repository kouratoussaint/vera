package com.fasosoft.vera.mobile.screens

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.fasosoft.vera.core.sync.PhoneCopy
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.EngineActivity
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.databinding.ScreenHomeBinding
import com.fasosoft.vera.mobile.motion.breathe
import com.fasosoft.vera.mobile.motion.countUp
import com.fasosoft.vera.mobile.motion.driveIn
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Formats
import com.fasosoft.vera.mobile.ui.Tab
import java.time.LocalTime

/**
 * Accueil (maquettes MobileAccueil et MobileAnime) avec la copie des données de Vera : compteur
 * qui défile, voiture qui entre puis flotte, cartes en cascade (carburant, santé, dernier trajet,
 * codes défaut), prochaines échéances ; bandeau « hors de portée » (maquette MobileHorsPortee).
 * Avant la première copie : l'écran d'attente.
 */
internal object HomeScreen {
    private const val EVENING_HOUR = 18

    fun create(inflater: LayoutInflater, parent: ViewGroup, actions: ScreenActions): View {
        val context = parent.context
        val copy = CopyStore.copy(context)
        if (!CopyStore.hasData(context)) return EmptyScreen.create(inflater, parent, Tab.HOME, actions)
        val b = ScreenHomeBinding.inflate(inflater, parent, false)
        b.header.headerTitle.setText(R.string.app_name)
        b.header.headerDot.breathe()
        PendingViews.banner(b.pending)
        hero(b, copy)
        HomeCards.fill(b, copy, inflater)
        b.car.driveIn()
        listOf(b.cardFuel, b.cardHealth, b.cardTrip, b.cardCodes, b.cardDeadlines).forEachIndexed { i, card ->
            card.rise(i)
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
        b.cardCodes.setOnClickListener {
            actions.play(Sound.TAP)
            context.startActivity(Intent(context, EngineActivity::class.java))
        }
        return b.root
    }

    private fun hero(b: ScreenHomeBinding, copy: PhoneCopy) {
        val context = b.root.context
        val vehicle = SyncRead.vehicle(copy)
        val greeting = if (LocalTime.now().hour < EVENING_HOUR) R.string.greeting_morning else R.string.greeting_evening
        b.vehicle.text = context.getString(R.string.home_vehicle, context.getString(greeting), vehicle?.name.orEmpty())
        val km = vehicle?.odometerKm?.toLong()
        if (km == null) {
            b.odometer.text = "—"
            b.miles.text = ""
            return
        }
        b.odometer.countUp(km, Formats::thousands)
        b.miles.countUp(Formats.miles(km)) { context.getString(R.string.unit_miles, Formats.thousands(it)) }
    }
}
