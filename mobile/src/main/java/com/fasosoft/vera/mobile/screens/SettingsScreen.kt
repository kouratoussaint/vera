package com.fasosoft.vera.mobile.screens

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import com.fasosoft.vera.core.sync.SyncProtocol
import com.fasosoft.vera.mobile.AppPrefs
import com.fasosoft.vera.mobile.BuildConfig
import com.fasosoft.vera.mobile.InfoActivity
import com.fasosoft.vera.mobile.PairingStore
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.databinding.ScreenSettingsBinding
import com.fasosoft.vera.mobile.motion.breathe
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.motion.spin
import com.fasosoft.vera.mobile.pairing.LinkState
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Haptics
import com.fasosoft.vera.mobile.ui.NightMode

/**
 * Réglages (maquettes MobileReglages et MobileAnime ; rangés en 0.14, planche MobileReglagesRanges)
 * en six groupes : Liaison (la Vera associée et sa synchronisation, icône qui tourne, son, message,
 * ou « Activer » si le Bluetooth est désactivé ; essai de la liaison), Outils, Vera (réglages de
 * l'autoradio), Sauvegarde et données, Cette appli, À propos ; puis « Oublier cette Vera », à part.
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
            b.syncNow.setText(
                if (state ==
                    LinkState.BLUETOOTH_OFF
                ) {
                    R.string.bluetooth_turn_on_short
                } else {
                    R.string.settings_check
                },
            )
            b.syncIcon.spin(stop = state != LinkState.SEARCHING)
            if (fresh) LinkViews.react(b.cardSync, state, actions)
        }
        b.syncNow.setOnClickListener {
            actions.play(Sound.TAP)
            Haptics.tap(b.syncNow)
            LinkActions.sync(actions)
        }
        PendingViews.banner(b.pending)
        PendingViews.rejected(b.rejected, inflater, actions)
        VeraCard.fill(b.cardVera, inflater, actions)
        PracticalRows.linkTools(b.cardLinkTools, inflater, actions)
        PracticalRows.tools(b.cardTools, inflater, actions)
        PracticalRows.data(b.cardPractical, inflater, actions)
        app(inflater, b, actions)
        about(inflater, b, actions)
        b.version.text = context.getString(R.string.settings_version, BuildConfig.VERSION_NAME, SyncProtocol.VERSION)
        listOf(b.cardSync, b.cardTools, b.cardVera, b.cardPractical, b.cardApp).forEachIndexed { i, card ->
            card.rise(i)
        }
        return b.root
    }

    /** Cette appli : Mode nuit, Rappels, Sons, Animations (rangés en 0.14 ; Ma voiture passe dans Vera en 0.16). */
    private fun app(inflater: LayoutInflater, b: ScreenSettingsBinding, actions: ScreenActions) {
        val context = b.root.context
        val prefs = AppPrefs(context)
        val night = Shown(context.getString(NightMode.short(prefs.night)), pending = false)
        SettingRows.value(inflater, b.cardApp, Setting(R.drawable.ic_vm_moon, R.string.settings_night), night) {
            NightSheet.show(context, actions)
        }
        val reminders = Setting(R.drawable.ic_vm_bell, R.string.settings_reminders, R.string.settings_reminders_detail)
        SettingRows.toggle(inflater, b.cardApp, reminders, prefs.reminders) {
            actions.play(Sound.TAP)
            prefs.reminders = it
            if (it) actions.askNotifications()
        }
        val alert = Setting(R.drawable.ic_vm_fuel, R.string.settings_fuel_alert, R.string.settings_fuel_alert_detail)
        SettingRows.toggle(inflater, b.cardApp, alert, prefs.fuelAlert) {
            actions.play(Sound.TAP)
            prefs.fuelAlert = it
            if (it) actions.askNotifications()
        }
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
    }

    /** À propos : Aide, Confidentialité (0.18), Licences ; puis « Oublier cette Vera » à part, en rouge (0.14). */
    private fun about(inflater: LayoutInflater, b: ScreenSettingsBinding, actions: ScreenActions) {
        val context = b.root.context
        SettingRows.link(inflater, b.cardAbout, Setting(R.drawable.ic_vm_help, R.string.help_setting)) {
            actions.play(Sound.TAP)
            InfoActivity.help(context)
        }
        val privacy = Setting(R.drawable.ic_vm_shield, R.string.privacy_title, R.string.privacy_setting_detail)
        SettingRows.link(inflater, b.cardAbout, privacy) {
            actions.play(Sound.TAP)
            InfoActivity.privacy(context)
        }
        SettingRows.link(inflater, b.cardAbout, Setting(R.drawable.ic_vm_papers, R.string.settings_licences)) {
            ForgetSheet.licences(context, actions::play)
        }
        val forget = Setting(R.drawable.ic_vm_trash, R.string.settings_forget, R.string.settings_forget_detail)
        val row = SettingRows.link(inflater, b.cardForget, forget) {
            ForgetSheet.show(context, actions::play, actions::forgetVera)
        }
        val red = ContextCompat.getColor(context, R.color.vm_danger_text)
        row.settingTitle.setTextColor(red)
        row.settingIcon.setColorFilter(red)
    }
}
