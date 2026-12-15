package com.fasosoft.vera.mobile.screens

import android.app.AlertDialog
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import com.fasosoft.vera.core.sync.SyncProtocol
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.AppPrefs
import com.fasosoft.vera.mobile.BuildConfig
import com.fasosoft.vera.mobile.PairingStore
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.car.CarPrefs
import com.fasosoft.vera.mobile.data.CopyStore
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

    /** Cette appli : Ma voiture (0.12), Mode nuit, Rappels, Sons, Animations (rangés en 0.14). */
    private fun app(inflater: LayoutInflater, b: ScreenSettingsBinding, actions: ScreenActions) {
        val context = b.root.context
        val prefs = AppPrefs(context)
        SettingRows.value(
            inflater,
            b.cardApp,
            Setting(R.drawable.ic_vm_car, R.string.settings_car),
            carShown(context),
        ) {
            CarSheet.show(context, actions)
        }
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

    /** Ma voiture (0.12) : « Photo », ou la silhouette et la couleur. */
    private fun carShown(context: Context): Shown {
        val prefs = CarPrefs(context)
        val text = if (prefs.hasPhoto()) {
            context.getString(R.string.car_photo_short)
        } else {
            val look = prefs.look(SyncRead.vehicle(CopyStore.copy(context))?.name)
            "${context.getString(look.shape.label)} · ${context.getString(look.color.label)}"
        }
        return Shown(text, pending = false)
    }

    /** À propos : Licences ; puis « Oublier cette Vera » à part, en rouge (0.14). */
    private fun about(inflater: LayoutInflater, b: ScreenSettingsBinding, actions: ScreenActions) {
        val context = b.root.context
        SettingRows.link(inflater, b.cardAbout, Setting(R.drawable.ic_vm_papers, R.string.settings_licences)) {
            actions.play(Sound.SHEET)
            AlertDialog.Builder(context).setTitle(R.string.settings_licences).setMessage(R.string.licences_text)
                .setPositiveButton(android.R.string.ok, null).show()
        }
        val forget = Setting(R.drawable.ic_vm_trash, R.string.settings_forget, R.string.settings_forget_detail)
        val row = SettingRows.link(inflater, b.cardForget, forget) {
            actions.play(Sound.SHEET)
            AlertDialog.Builder(context).setTitle(R.string.forget_title).setMessage(R.string.forget_text)
                .setPositiveButton(R.string.forget) { _, _ -> actions.forgetVera() }
                .setNegativeButton(android.R.string.cancel, null).show()
        }
        val red = ContextCompat.getColor(context, R.color.vm_danger_text)
        row.settingTitle.setTextColor(red)
        row.settingIcon.setColorFilter(red)
    }
}
