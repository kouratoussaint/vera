package com.fasosoft.vera.launcher

import android.Manifest
import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import com.fasosoft.vera.R
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.launcher.BigBlock
import com.fasosoft.vera.feature.launcher.LauncherConfig
import com.fasosoft.vera.feature.launcher.MediaBlock
import com.fasosoft.vera.feature.launcher.SideBlock
import com.fasosoft.vera.service.MicrophonePermission
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.expandTouch
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.ui.views.ToggleView

/**
 * Personnaliser l'accueil (maquette LanceurReglages) : blocs A, B et C, raccourcis 1 à 8, thème,
 * mot de réveil, retour automatique, applis peu utilisées, et lanceur d'origine.
 */
class LauncherSettingsActivity : VeraActivity() {
    private lateinit var store: LauncherStore
    private lateinit var targets: LauncherTargets
    private lateinit var picker: ShortcutPicker
    private lateinit var preferences: VeraPreferences
    private var wake: ToggleView? = null

    private val microphone = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        VeraService.setWakeWord(this, granted)
        wake?.isChecked = granted
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_launcher_settings)
        // Maquette LanceurReglages : fond uni, sans les halos d'Aurore (le liseré d'Harmattan reste)
        if (Color.alpha(themeColor(R.attr.veraGlow1)) > 0) {
            findViewById<View>(R.id.settingsRoot).setBackgroundColor(themeColor(R.attr.veraBackground))
        }
        preferences = VeraPreferences(this)
        store = LauncherStore(this)
        targets = LauncherTargets(this, InstalledApps(this))
        picker = ShortcutPicker(this, targets, store, LauncherActivity.styleOf(preferences.theme))
        findViewById<View>(R.id.back).apply {
            setOnClickListener { finish() }
            expandTouch()
        }
        themeCards(findViewById(R.id.settingsThemes), preferences.theme)
        toggles()
    }

    override fun onResume() {
        super.onResume()
        targets.reload()
        slots()
        mode()
    }

    /** « Ce que montre l'accueil » : neuf lignes, comme la maquette. */
    private fun slots() {
        val config = store.config
        val shortcuts = config.shortcuts(LauncherActivity.styleOf(preferences.theme)).map(targets::button)
        val name = { index: Int ->
            shortcuts[index].let { if (it.missing) getString(R.string.launcher_slot_missing, it.label) else it.label }
        }
        val container = findViewById<LinearLayout>(R.id.settingsSlots)
        container.removeAllViews()
        slot(container, "A", getString(R.string.launcher_slot_big), getString(bigLabel(config.big))) {
            choose(BigBlock.entries, ::bigLabel) { value -> store.update { it.copy(big = value) } }
        }
        slot(container, "B", getString(R.string.launcher_slot_media), getString(mediaLabel(config.media))) {
            choose(MediaBlock.entries, ::mediaLabel) { value -> store.update { it.copy(media = value) } }
        }
        slot(container, "C", getString(R.string.launcher_slot_side), getString(sideLabel(config.side))) {
            choose(SideBlock.entries, ::sideLabel) { value -> store.update { it.copy(side = value) } }
        }
        for (index in 0 until GROUP_START) {
            slot(container, "${index + 1}", getString(R.string.launcher_slot_shortcut, index + 1), name(index)) {
                picker.pick(index, ::slots)
            }
        }
        val group = (GROUP_START until LauncherConfig.SETTABLE)
        slot(
            container,
            "${GROUP_START + 1}",
            getString(R.string.launcher_slot_group),
            group.joinToString(", ") {
                name(it)
            },
        ) {
            chooseInGroup(group.toList(), name)
        }
        slot(
            container,
            "8",
            getString(R.string.launcher_slot_shortcut, ALL_INDEX),
            getString(R.string.launcher_all_fixed),
        ) {
            Toast.makeText(this, R.string.launcher_fixed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun slot(container: LinearLayout, badge: String, label: String, value: String, change: () -> Unit) {
        val row = LayoutInflater.from(this).inflate(R.layout.item_launcher_slot, container, false)
        row.findViewById<TextView>(R.id.slotBadge).text = badge
        row.findViewById<TextView>(R.id.slotName).text = label
        row.findViewById<TextView>(R.id.slotValue).text = value
        row.findViewById<View>(R.id.slotChange).apply {
            contentDescription = "${getString(R.string.launcher_change)} : $label"
            setOnClickListener { change() }
            expandTouch()
        }
        container.addView(row)
    }

    private fun <T> choose(values: List<T>, label: (T) -> Int, apply: (T) -> Unit) {
        AlertDialog.Builder(this)
            .setItems(values.map { getString(label(it)) }.toTypedArray()) { _, which ->
                apply(values[which])
                slots()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun chooseInGroup(indexes: List<Int>, name: (Int) -> String) {
        AlertDialog.Builder(this)
            .setTitle(R.string.launcher_pick_which)
            .setItems(
                indexes.map {
                    getString(R.string.launcher_pin_slot, it + 1, name(it))
                }.toTypedArray(),
            ) { _, which ->
                picker.pick(indexes[which], ::slots)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun toggles() {
        val container = findViewById<LinearLayout>(R.id.settingsToggles)
        wake = toggleRow(container, R.string.launcher_toggle_wake, preferences.wakeWordEnabled) { on ->
            if (on && !MicrophonePermission.granted(this)) {
                microphone.launch(Manifest.permission.RECORD_AUDIO)
            } else {
                VeraService.setWakeWord(this, on)
            }
        }
        toggleRow(container, R.string.launcher_toggle_return, store.config.returnHome) { on ->
            store.update { it.copy(returnHome = on) }
        }
        toggleRow(container, R.string.launcher_toggle_hide, store.config.hideUnused) { on ->
            store.update { it.copy(hideUnused = on) }
        }
        toggleRow(container, R.string.launcher_toggle_music, store.config.keepMusic) { on ->
            store.update { it.copy(keepMusic = on) }
        }
    }

    /** Revenir au lanceur d'origine, ou utiliser Vera comme écran d'accueil. */
    private fun mode() {
        val enabled = LauncherMode.enabled(this)
        val button = findViewById<View>(R.id.settingsMode)
        val color = themeColor(if (enabled) R.attr.veraDanger else R.attr.veraOnAccent)
        button.background = getDrawable(if (enabled) R.drawable.bg_l_revert else R.drawable.bg_l_enable)
        findViewById<ImageView>(R.id.settingsModeIcon).apply {
            setImageResource(if (enabled) R.drawable.ic_m_restore else R.drawable.ic_m_home)
            imageTintList = android.content.res.ColorStateList.valueOf(color)
        }
        findViewById<TextView>(R.id.settingsModeText).apply {
            setText(if (enabled) R.string.launcher_revert else R.string.launcher_enable)
            setTextColor(color)
        }
        // Une ligne d'aide seulement quand il reste quelque chose à faire
        val hint = when {
            !enabled -> R.string.launcher_mode_off
            LauncherMode.isDefault(this) -> null
            else -> R.string.launcher_mode_pending
        }
        findViewById<TextView>(R.id.settingsModeHint).apply {
            visibility = if (hint == null) View.GONE else View.VISIBLE
            hint?.let(::setText)
        }
        button.setOnClickListener {
            if (enabled) LauncherMode.disable(this) else LauncherMode.enable(this)
            mode()
        }
    }

    private companion object {
        const val GROUP_START = 4
        const val ALL_INDEX = 8

        fun bigLabel(value: BigBlock) = when (value) {
            BigBlock.VERA_FULL -> R.string.launcher_big_full
            BigBlock.VERA_NO_SPEED -> R.string.launcher_big_no_speed
        }

        fun mediaLabel(value: MediaBlock) = when (value) {
            MediaBlock.AUTO -> R.string.launcher_media_auto
            MediaBlock.HIDDEN -> R.string.launcher_hidden
        }

        fun sideLabel(value: SideBlock) = when (value) {
            SideBlock.BOTH -> R.string.launcher_side_both
            SideBlock.NAVIGATION -> R.string.launcher_side_navigation
            SideBlock.VEHICLE -> R.string.launcher_side_vehicle
            SideBlock.HIDDEN -> R.string.launcher_hidden
        }
    }
}
