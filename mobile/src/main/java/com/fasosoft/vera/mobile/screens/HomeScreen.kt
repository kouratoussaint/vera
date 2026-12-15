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
import com.fasosoft.vera.mobile.car.CarPhoto
import com.fasosoft.vera.mobile.car.CarPrefs
import com.fasosoft.vera.mobile.car.VeraCar
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.VeraVersion
import com.fasosoft.vera.mobile.databinding.ScreenHomeBinding
import com.fasosoft.vera.mobile.motion.countUp
import com.fasosoft.vera.mobile.motion.driveIn
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.motion.spin
import com.fasosoft.vera.mobile.pairing.LinkState
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Formats
import com.fasosoft.vera.mobile.ui.Haptics
import com.fasosoft.vera.mobile.ui.Icons
import com.fasosoft.vera.mobile.ui.Tab
import java.time.LocalTime

/**
 * Accueil (maquettes MobileAccueil et MobileAnime) avec la copie des données de Vera : compteur
 * qui défile, voiture qui entre puis flotte, cartes en cascade (carburant, santé, dernier trajet,
 * codes défaut), prochaines échéances ; bandeau « hors de portée » (maquette MobileHorsPortee) ;
 * pastille de l'en-tête qui synchronise, avec son icône (0.8) ; voiture de « Ma voiture » et petites
 * icônes des cartes (0.12) ; rangée « Outils » (0.14).
 * Avant la première copie : l'écran d'attente.
 */
internal object HomeScreen {
    private const val EVENING_HOUR = 18
    private const val CAR_WIDTH_DP = 300
    private const val PHOTO_HEIGHT_DP = 160
    private const val PENDING_ICON_DP = 14

    fun create(inflater: LayoutInflater, parent: ViewGroup, actions: ScreenActions): View {
        val context = parent.context
        val copy = CopyStore.copy(context)
        if (!CopyStore.hasData(context)) return EmptyScreen.create(inflater, parent, Tab.HOME, actions)
        val b = ScreenHomeBinding.inflate(inflater, parent, false)
        b.header.headerTitle.setText(R.string.app_name)
        PendingViews.banner(b.pending)
        hero(b, copy)
        HomeCards.fill(b, copy, inflater)
        HomeBilan.fill(b.bilan, copy, actions)
        HomeTools.fill(b.toolsRow, copy, actions)
        Icons.lead(b.labelTools, R.drawable.ic_vm_maintenance)
        car(b, SyncRead.vehicle(copy)?.name, actions)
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

    /**
     * La voiture (0.12, planche MobileVoitureAccueil) : la photo de « Ma voiture » s'il y en a une,
     * sinon la silhouette d'après le modèle, dans sa couleur (gardés par Vera depuis 0.16 ; en attente :
     * ligne ambre sous la voiture). La toucher ouvre « Ma voiture ».
     */
    private fun car(b: ScreenHomeBinding, name: String?, actions: ScreenActions) {
        val context = b.root.context
        val prefs = CarPrefs(context)
        val vera = if (VeraVersion.keepsCar(context)) VeraCar.read(context) else VeraCar()
        b.carPending.visibility = if (vera.pending) View.VISIBLE else View.GONE
        if (vera.pending) Icons.lead(b.carPending, R.drawable.ic_vm_clock, PENDING_ICON_DP, R.color.vm_warning)
        val width = (CAR_WIDTH_DP * context.resources.displayMetrics.density).toInt()
        val photo = if (prefs.hasPhoto()) CarPhoto.load(prefs.photo, width) else null
        if (photo != null) {
            b.car.layoutParams.height = (PHOTO_HEIGHT_DP * context.resources.displayMetrics.density).toInt()
            b.car.photo(photo)
            b.car.contentDescription = context.getString(R.string.car_home_photo)
        } else {
            val look = prefs.look(name, vera)
            b.car.car(look.shape, look.color)
            b.car.contentDescription = context.getString(
                R.string.car_home_drawing,
                context.getString(look.shape.label).lowercase(),
                context.getString(look.color.label).lowercase(),
            )
            b.car.driveIn()
        }
        b.car.setOnClickListener { CarSheet.show(context, actions) }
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
