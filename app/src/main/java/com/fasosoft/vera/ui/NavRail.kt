package com.fasosoft.vera.ui

import android.app.Activity
import android.content.Intent
import com.fasosoft.vera.MainActivity
import com.fasosoft.vera.audio.AudioSettingsActivity
import com.fasosoft.vera.databinding.ViewNavRailBinding
import com.fasosoft.vera.speed.SpeedSettingsActivity

/** Barre latérale commune aux écrans (maquettes : Accueil, Vitesse). */
object NavRail {
    /** [AUDIO] n'a pas de bouton : on y arrive depuis la carte « Voix de Vera ». */
    enum class Destination { HOME, SPEED, AUDIO }

    fun bind(activity: Activity, rail: ViewNavRailBinding, current: Destination) {
        rail.navHome.isSelected = current == Destination.HOME
        rail.navSpeed.isSelected = current == Destination.SPEED
        rail.navHome.setOnClickListener { go(activity, current, Destination.HOME) }
        rail.navSpeed.setOnClickListener { go(activity, current, Destination.SPEED) }
    }

    private fun go(activity: Activity, current: Destination, target: Destination) {
        if (current == target) return
        val screen = when (target) {
            Destination.HOME -> MainActivity::class.java
            Destination.SPEED -> SpeedSettingsActivity::class.java
            Destination.AUDIO -> AudioSettingsActivity::class.java
        }
        activity.startActivity(Intent(activity, screen).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
    }
}
