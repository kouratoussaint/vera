package com.fasosoft.vera.ui

import android.app.Activity
import android.content.Intent
import com.fasosoft.vera.MainActivity
import com.fasosoft.vera.databinding.ViewNavRailBinding
import com.fasosoft.vera.followup.FollowUpActivity
import com.fasosoft.vera.fuel.FuelActivity
import com.fasosoft.vera.obd.ObdActivity
import com.fasosoft.vera.speed.SpeedSettingsActivity

/**
 * Barre latérale commune aux écrans : Accueil, Vitesse, Suivi, Carburant, Moteur, Réglages.
 * Les écrans Apparence, Son de Vera, Journal et Mise à jour s'ouvrent depuis Réglages, qui reste
 * sélectionné quand on y est.
 */
object NavRail {
    enum class Destination { HOME, SPEED, FOLLOW_UP, FUEL, ENGINE, SETTINGS }

    fun bind(activity: Activity, rail: ViewNavRailBinding, current: Destination) {
        val buttons = mapOf(
            Destination.HOME to rail.navHome,
            Destination.SPEED to rail.navSpeed,
            Destination.FOLLOW_UP to rail.navFollowUp,
            Destination.FUEL to rail.navFuel,
            Destination.ENGINE to rail.navEngine,
            Destination.SETTINGS to rail.navSettings,
        )
        buttons.forEach { (destination, button) ->
            button.isSelected = destination == current
            button.setOnClickListener { go(activity, destination) }
        }
    }

    private fun go(activity: Activity, target: Destination) {
        val screen = when (target) {
            Destination.HOME -> MainActivity::class.java
            Destination.SPEED -> SpeedSettingsActivity::class.java
            Destination.FOLLOW_UP -> FollowUpActivity::class.java
            Destination.FUEL -> FuelActivity::class.java
            Destination.ENGINE -> ObdActivity::class.java
            Destination.SETTINGS -> SettingsActivity::class.java
        }
        if (activity.javaClass == screen) return
        activity.startActivity(Intent(activity, screen).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
    }
}
