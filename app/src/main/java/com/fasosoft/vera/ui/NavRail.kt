package com.fasosoft.vera.ui

import android.app.Activity
import android.content.Intent
import com.fasosoft.vera.MainActivity
import com.fasosoft.vera.audio.AudioSettingsActivity
import com.fasosoft.vera.databinding.ViewNavRailBinding
import com.fasosoft.vera.followup.FollowUpActivity
import com.fasosoft.vera.fuel.FuelActivity
import com.fasosoft.vera.obd.ObdActivity
import com.fasosoft.vera.speed.SpeedSettingsActivity

/** Barre latérale commune aux écrans : Accueil, Vitesse, Suivi, Carburant, Moteur. */
object NavRail {
    /** [AUDIO] n'a pas de bouton : on y arrive depuis la carte « Voix de Vera ». */
    enum class Destination { HOME, SPEED, FOLLOW_UP, FUEL, ENGINE, AUDIO }

    fun bind(activity: Activity, rail: ViewNavRailBinding, current: Destination) {
        rail.navHome.isSelected = current == Destination.HOME
        rail.navSpeed.isSelected = current == Destination.SPEED
        rail.navFollowUp.isSelected = current == Destination.FOLLOW_UP
        rail.navFuel.isSelected = current == Destination.FUEL
        rail.navEngine.isSelected = current == Destination.ENGINE
        rail.navHome.setOnClickListener { go(activity, current, Destination.HOME) }
        rail.navSpeed.setOnClickListener { go(activity, current, Destination.SPEED) }
        rail.navFollowUp.setOnClickListener { go(activity, current, Destination.FOLLOW_UP) }
        rail.navFuel.setOnClickListener { go(activity, current, Destination.FUEL) }
        rail.navEngine.setOnClickListener { go(activity, current, Destination.ENGINE) }
    }

    private fun go(activity: Activity, current: Destination, target: Destination) {
        if (current == target) return
        val screen = when (target) {
            Destination.HOME -> MainActivity::class.java
            Destination.SPEED -> SpeedSettingsActivity::class.java
            Destination.FOLLOW_UP -> FollowUpActivity::class.java
            Destination.FUEL -> FuelActivity::class.java
            Destination.ENGINE -> ObdActivity::class.java
            Destination.AUDIO -> AudioSettingsActivity::class.java
        }
        activity.startActivity(Intent(activity, screen).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
    }
}
