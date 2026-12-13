package com.fasosoft.vera.mobile.screens

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import com.fasosoft.vera.core.sync.PhoneCopy
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.EngineActivity
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.databinding.ScreenHomeBinding
import com.fasosoft.vera.mobile.motion.countUp
import com.fasosoft.vera.mobile.motion.driveIn
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.motion.spin
import com.fasosoft.vera.mobile.pairing.LinkState
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Formats
import com.fasosoft.vera.mobile.ui.Haptics
import com.fasosoft.vera.mobile.ui.Tab
import java.time.LocalTime

/**
 * Accueil (maquettes MobileAccueil et MobileAnime) avec la copie des données de Vera : compteur
 * qui défile, voiture qui entre puis flotte, cartes en cascade (carburant, santé, dernier trajet,
 * codes défaut), prochaines échéances ; bandeau « hors de portée » (maquette MobileHorsPortee) ;
 * pastille de l'en-tête qui synchronise, avec son icône (0.8).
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
        PendingViews.banner(b.pending)
        hero(b, copy)
        HomeCards.fill(b, copy, inflater)
        b.car.driveIn()
        listOf(b.cardFuel, b.cardHealth, b.cardTrip, b.cardCodes, b.cardDeadlines).forEachIndexed { i, card ->
            card.rise(i)
        }
        syncButton(b, actions)
        actions.link.observe { state, fresh ->
            LinkViews.chip(b.header, state)
            b.header.headerChip.isEnabled = state != LinkState.SEARCHING
            b.header.headerSync.spin(stop = state != LinkState.SEARCHING)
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

    /**
     * Synchroniser d'un geste : la pastille de l'en-tête porte une petite icône à la place du point
     * et se touche (ou active le Bluetooth s'il est désactivé).
     */
    private fun syncButton(b: ScreenHomeBinding, actions: ScreenActions) {
        val sync = b.header.headerChip
        b.header.headerSync.visibility = View.VISIBLE
        b.header.headerDot.visibility = View.GONE
        sync.contentDescription = b.root.context.getString(R.string.home_sync)
        sync.foreground = ContextCompat.getDrawable(b.root.context, R.drawable.bg_chip_touch)
        sync.setOnClickListener {
            actions.play(Sound.TAP)
            Haptics.tap(sync)
            LinkActions.sync(actions)
        }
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
