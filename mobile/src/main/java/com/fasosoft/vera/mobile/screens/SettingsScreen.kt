package com.fasosoft.vera.mobile.screens

import android.app.AlertDialog
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.fasosoft.vera.mobile.AppPrefs
import com.fasosoft.vera.mobile.BuildConfig
import com.fasosoft.vera.mobile.LinkTestActivity
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.databinding.ScreenSettingsBinding
import com.fasosoft.vera.mobile.motion.breathe
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.motion.spin
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Haptics

/**
 * Réglages (maquettes MobileReglages et MobileAnime) : la liaison avec Vera (synchronisation
 * d'exemple : icône qui tourne, son, message), les sons et les animations de l'appli, l'essai de
 * liaison du lot M0 et les licences. Les réglages de Vera viendront au lot M2.
 */
internal object SettingsScreen {
    private const val SYNC_MS = 1400L

    fun create(inflater: LayoutInflater, parent: ViewGroup, actions: ScreenActions): View {
        val b = ScreenSettingsBinding.inflate(inflater, parent, false)
        val context = parent.context
        val prefs = AppPrefs(context)
        b.header.headerTitle.setText(R.string.tab_settings)
        b.header.headerDot.breathe()
        b.syncState.text =
            context.getString(R.string.settings_sync_state, context.getString(R.string.settings_sync_ago))
        b.syncNow.setOnClickListener { sync(b, actions) }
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
        val test = Setting(R.drawable.ic_vm_bluetooth, R.string.settings_test, R.string.settings_test_detail)
        SettingRows.link(inflater, b.cardApp, test) {
            actions.play(Sound.TAP)
            context.startActivity(Intent(context, LinkTestActivity::class.java))
        }
        SettingRows.link(inflater, b.cardApp, Setting(R.drawable.ic_vm_report, R.string.settings_licences)) {
            actions.play(Sound.SHEET)
            AlertDialog.Builder(context).setTitle(R.string.settings_licences).setMessage(R.string.licences_text)
                .setPositiveButton(android.R.string.ok, null).show()
        }
        b.version.text = context.getString(R.string.settings_version, BuildConfig.VERSION_NAME)
        listOf(b.cardSync, b.cardApp).forEachIndexed { i, card -> card.rise(i) }
        return b.root
    }

    /** Synchronisation d'exemple (la vraie arrive au lot M1) : attente, son, message en haut. */
    private fun sync(b: ScreenSettingsBinding, actions: ScreenActions) {
        val context = b.root.context
        actions.play(Sound.TAP)
        Haptics.tap(b.syncNow)
        b.syncNow.isEnabled = false
        b.syncIcon.spin()
        b.syncState.text = context.getString(R.string.settings_syncing)
        b.root.postDelayed({
            b.syncIcon.spin(stop = true)
            b.syncNow.isEnabled = true
            b.syncState.text =
                context.getString(R.string.settings_sync_state, context.getString(R.string.settings_sync_now))
            actions.play(Sound.SYNC)
            Haptics.success(b.syncNow)
            actions.toast(context.getString(R.string.toast_synced))
        }, SYNC_MS)
    }
}
