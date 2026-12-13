package com.fasosoft.vera.mobile.screens

import android.app.AlertDialog
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.fasosoft.vera.core.sync.SyncProtocol
import com.fasosoft.vera.mobile.AppPrefs
import com.fasosoft.vera.mobile.BuildConfig
import com.fasosoft.vera.mobile.EngineActivity
import com.fasosoft.vera.mobile.LinkTestActivity
import com.fasosoft.vera.mobile.PairingStore
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.databinding.ScreenSettingsBinding
import com.fasosoft.vera.mobile.motion.breathe
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.motion.spin
import com.fasosoft.vera.mobile.pairing.LinkState
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Haptics

/**
 * Réglages (maquettes MobileReglages et MobileAnime) : la Vera associée et sa synchronisation (icône
 * qui tourne, son, message), les sons et les animations de l'appli, les lieux des trajets, moteur et
 * clim, l'essai de liaison du lot M0, « Oublier cette Vera » et les licences. Les réglages de Vera
 * viendront au lot M2.
 */
internal object SettingsScreen {
    fun create(inflater: LayoutInflater, parent: ViewGroup, actions: ScreenActions): View {
        val b = ScreenSettingsBinding.inflate(inflater, parent, false)
        val context = parent.context
        b.header.headerTitle.setText(R.string.tab_settings)
        b.header.headerDot.breathe()
        PairingStore.load(context)?.let { b.veraName.text = it.veraName }
        actions.link.observe { state, fresh ->
            LinkViews.chip(b.header, state)
            b.syncState.text = context.getString(R.string.settings_link_state, b.header.headerState.text)
            b.syncNow.isEnabled = state != LinkState.SEARCHING
            b.syncIcon.spin(stop = state != LinkState.SEARCHING)
            if (fresh) LinkViews.react(b.cardSync, state, actions)
        }
        b.syncNow.setOnClickListener {
            actions.play(Sound.TAP)
            Haptics.tap(b.syncNow)
            actions.link.check(asked = true)
        }
        PendingViews.banner(b.pending)
        PendingViews.rejected(b.rejected, inflater, actions)
        VeraCard.fill(b.cardVera, inflater, actions)
        PracticalRows.fill(b.cardPractical, inflater, actions)
        toggles(inflater, b, actions)
        links(inflater, b, actions)
        b.version.text = context.getString(R.string.settings_version, BuildConfig.VERSION_NAME, SyncProtocol.VERSION)
        listOf(b.cardSync, b.cardVera, b.cardPractical, b.cardApp).forEachIndexed { i, card -> card.rise(i) }
        return b.root
    }

    /** Sons de l'appli, Animations, Lieux des trajets. */
    private fun toggles(inflater: LayoutInflater, b: ScreenSettingsBinding, actions: ScreenActions) {
        val context = b.root.context
        val prefs = AppPrefs(context)
        SettingRows.toggle(
            inflater,
            b.cardApp,
            Setting(R.drawable.ic_vm_sound, R.string.settings_sounds),
            prefs.sound,
        ) {
            prefs.sound = it
            if (it) actions.play(Sound.TAP)
        }
        SettingRows.toggle(
            inflater,
            b.cardApp,
            Setting(R.drawable.ic_vm_motion, R.string.settings_motion),
            prefs.motion,
        ) {
            actions.play(Sound.TAP)
            prefs.motion = it
            actions.toast(context.getString(if (it) R.string.toast_motion_on else R.string.toast_motion_off))
        }
        SettingRows.toggle(
            inflater,
            b.cardApp,
            Setting(R.drawable.ic_vm_place, R.string.settings_places, R.string.settings_places_detail),
            prefs.places,
        ) {
            actions.play(Sound.TAP)
            prefs.places = it
        }
    }

    /** Moteur et clim, Essai de la liaison, Oublier cette Vera, Licences. */
    private fun links(inflater: LayoutInflater, b: ScreenSettingsBinding, actions: ScreenActions) {
        val context = b.root.context
        val engine = Setting(R.drawable.ic_vm_engine, R.string.settings_engine, R.string.settings_engine_detail)
        SettingRows.link(inflater, b.cardApp, engine) {
            actions.play(Sound.TAP)
            context.startActivity(Intent(context, EngineActivity::class.java))
        }
        val test = Setting(R.drawable.ic_vm_bluetooth, R.string.settings_test, R.string.settings_test_detail)
        SettingRows.link(inflater, b.cardApp, test) {
            actions.play(Sound.TAP)
            context.startActivity(Intent(context, LinkTestActivity::class.java))
        }
        val forget = Setting(R.drawable.ic_vm_lock, R.string.settings_forget, R.string.settings_forget_detail)
        SettingRows.link(inflater, b.cardApp, forget) {
            actions.play(Sound.SHEET)
            AlertDialog.Builder(context).setTitle(R.string.forget_title).setMessage(R.string.forget_text)
                .setPositiveButton(R.string.forget) { _, _ -> actions.forgetVera() }
                .setNegativeButton(android.R.string.cancel, null).show()
        }
        SettingRows.link(inflater, b.cardApp, Setting(R.drawable.ic_vm_report, R.string.settings_licences)) {
            actions.play(Sound.SHEET)
            AlertDialog.Builder(context).setTitle(R.string.settings_licences).setMessage(R.string.licences_text)
                .setPositiveButton(android.R.string.ok, null).show()
        }
    }
}
