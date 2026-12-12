package com.fasosoft.vera.mobile

import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import com.fasosoft.vera.mobile.databinding.ActivityMainBinding
import com.fasosoft.vera.mobile.motion.Easing
import com.fasosoft.vera.mobile.motion.enterScreen
import com.fasosoft.vera.mobile.screens.EmptyScreen
import com.fasosoft.vera.mobile.screens.HomeScreen
import com.fasosoft.vera.mobile.screens.ScreenActions
import com.fasosoft.vera.mobile.screens.SettingsScreen
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.sound.SoundPlayer
import com.fasosoft.vera.mobile.ui.GlowDrawable
import com.fasosoft.vera.mobile.ui.Tab
import com.fasosoft.vera.mobile.ui.Toaster

/**
 * Vera Mobile 0.2 : l'appli d'après les maquettes du Labo, en données d'exemple. Cinq onglets
 * dans la barre du bas ; chaque changement d'onglet fait glisser l'écran depuis le côté de
 * l'onglet choisi. L'essai de liaison du lot M0 reste dans Réglages.
 */
class MainActivity :
    ComponentActivity(),
    ScreenActions {
    private lateinit var binding: ActivityMainBinding
    private lateinit var sounds: SoundPlayer
    private lateinit var toaster: Toaster
    private var current = Tab.HOME

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.background = GlowDrawable(this)
        sounds = SoundPlayer(this)
        toaster = Toaster(binding.toast, binding.toastText)
        current = savedInstanceState?.getString(STATE_TAB)?.let { name -> Tab.entries.firstOrNull { it.name == name } }
            ?: Tab.HOME
        binding.tabs.onSelect = ::go
        binding.tabs.select(current, animate = false)
        show(current, direction = 0)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_TAB, current.name)
    }

    override fun go(tab: Tab) {
        if (tab == current) return
        val direction = Easing.direction(current.ordinal, tab.ordinal)
        current = tab
        play(Sound.NAV)
        binding.tabs.select(tab)
        show(tab, direction)
    }

    override fun play(sound: Sound) = sounds.play(sound)

    override fun toast(text: CharSequence) = toaster.show(text)

    private fun show(tab: Tab, direction: Int) {
        binding.screen.removeAllViews()
        val view: View = when (tab) {
            Tab.HOME -> HomeScreen.create(layoutInflater, binding.screen, this)
            Tab.SETTINGS -> SettingsScreen.create(layoutInflater, binding.screen, this)
            else -> EmptyScreen.create(layoutInflater, binding.screen, tab)
        }
        binding.screen.addView(view)
        if (direction != 0) view.enterScreen(direction)
    }

    private companion object {
        const val STATE_TAB = "onglet"
    }
}
