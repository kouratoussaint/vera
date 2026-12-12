package com.fasosoft.vera.mobile.screens

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.widget.TextView
import com.fasosoft.vera.core.sync.ChangeKinds
import com.fasosoft.vera.core.sync.SettingChange
import com.fasosoft.vera.core.sync.SettingKeys
import com.fasosoft.vera.core.sync.SpeedData
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.changes.Changes
import com.fasosoft.vera.mobile.data.VeraValues
import com.fasosoft.vera.mobile.databinding.ItemStepperBinding
import com.fasosoft.vera.mobile.databinding.ViewNoteBinding
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Field
import com.fasosoft.vera.mobile.ui.Sheet
import kotlinx.serialization.json.JsonPrimitive

/** Un réglage de Vera à envoyer : clé de la liste blanche, valeur, et ce qu'on en dit (« le seuil Route »). */
internal class Asked(val key: String, val value: JsonPrimitive, val label: String)

/** Fenêtres des réglages de Vera (lot M2) : chaque valeur changée part comme un changement `SETTING`. */
internal object VeraSheets {
    private const val CLOSE_MS = 700L

    fun theme(context: Context, values: VeraValues, actions: ScreenActions) {
        val sheet = open(context, R.string.vera_theme, actions)
        var chosen = values.theme().value
        val rows = VeraValues.THEMES.map { (key, name) ->
            val row = LayoutInflater.from(context).inflate(R.layout.item_choice, sheet.content, false) as TextView
            row.text = name
            row.isSelected = key == chosen
            sheet.content.addView(row)
            key to row
        }
        rows.forEach { (key, row) ->
            row.setOnClickListener {
                actions.play(Sound.TAP)
                chosen = key
                rows.forEach { (other, view) -> view.isSelected = other == key }
            }
        }
        save(sheet, actions) {
            listOfNotNull(
                Asked(SettingKeys.THEME, JsonPrimitive(chosen), context.getString(R.string.label_theme))
                    .takeIf { chosen != values.theme().value },
            )
        }
    }

    fun speed(context: Context, speed: SpeedData, values: VeraValues, actions: ScreenActions) {
        val sheet = open(context, R.string.vera_speed_title, actions)
        val limits = speed.profiles.associate { it.id to values.limit(it).value }.toMutableMap()
        speed.profiles.forEach { profile ->
            val row = ItemStepperBinding.inflate(LayoutInflater.from(context), sheet.content, true)
            row.stepName.text = profile.name
            row.stepMinus.contentDescription = context.getString(R.string.step_less, profile.name)
            row.stepPlus.contentDescription = context.getString(R.string.step_more, profile.name)
            fun show() {
                row.stepValue.text = context.getString(R.string.unit_kmh, limits.getValue(profile.id))
            }
            show()
            row.stepMinus.setOnClickListener {
                step(limits, profile.id, -VeraValues.LIMIT_STEP, actions).also { show() }
            }
            row.stepPlus.setOnClickListener { step(limits, profile.id, VeraValues.LIMIT_STEP, actions).also { show() } }
        }
        save(sheet, actions) {
            speed.profiles.filter { limits[it.id] != values.limit(it).value }.map {
                Asked(
                    SettingKeys.SPEED_LIMIT + it.id,
                    JsonPrimitive(limits.getValue(it.id)),
                    context.getString(R.string.label_limit, it.name),
                )
            }
        }
    }

    fun announces(context: Context, values: VeraValues, actions: ScreenActions) {
        val sheet = open(context, R.string.vera_announces, actions)
        val chosen = VeraValues.ANNOUNCEMENTS.associate { it.first to values.announce(it.first).value }.toMutableMap()
        VeraValues.ANNOUNCEMENTS.forEach { (key, name) ->
            val row = SettingRows.toggle(
                LayoutInflater.from(context),
                sheet.content,
                Setting(R.drawable.ic_vm_bell, R.string.app_name),
                chosen.getValue(key),
            ) {
                actions.play(Sound.TAP)
                chosen[key] = it
            }
            row.settingTitle.text = name
        }
        save(sheet, actions) {
            VeraValues.ANNOUNCEMENTS.filter { chosen[it.first] != values.announce(it.first).value }.map { (key, name) ->
                Asked(
                    SettingKeys.ANNOUNCE + key,
                    JsonPrimitive(chosen.getValue(key)),
                    context.getString(R.string.label_announce, name),
                )
            }
        }
    }

    fun names(context: Context, driver: String, vehicle: String, actions: ScreenActions) {
        val sheet = open(context, R.string.vera_names, actions)
        val first = Field.add(sheet.content, R.string.vera_driver, "", Field.Companion.Kind.TEXT)
        val car = Field.add(sheet.content, R.string.vera_vehicle, "", Field.Companion.Kind.TEXT)
        first.text = driver
        car.text = vehicle
        save(sheet, actions) {
            listOfNotNull(
                Asked(
                    SettingKeys.DRIVER_NAME,
                    JsonPrimitive(first.text.trim()),
                    context.getString(R.string.label_driver),
                )
                    .takeIf { first.text.trim() != driver },
                Asked(
                    SettingKeys.VEHICLE_NAME,
                    JsonPrimitive(car.text.trim()),
                    context.getString(R.string.label_vehicle),
                )
                    .takeIf { car.text.trim() != vehicle },
            )
        }
    }

    private fun open(context: Context, title: Int, actions: ScreenActions): Sheet {
        actions.play(Sound.SHEET)
        return Sheet(context, context.getString(title))
    }

    private fun step(limits: MutableMap<String, Int>, id: String, delta: Int, actions: ScreenActions) {
        actions.play(Sound.TAP)
        limits[id] = (limits.getValue(id) + delta).coerceIn(VeraValues.LIMITS)
    }

    /** Note « à l'arrêt », bouton Enregistrer : chaque valeur changée part dans la file. */
    private fun save(sheet: Sheet, actions: ScreenActions, asked: () -> List<Asked>) {
        val context = sheet.content.context
        ViewNoteBinding.inflate(
            LayoutInflater.from(context),
            sheet.content,
            true,
        ).noteText.setText(R.string.vera_settings_note)
        sheet.save.idle(R.drawable.ic_vm_done_bold, R.string.task_save) {
            val changes = asked()
            if (changes.isEmpty()) {
                sheet.dismiss()
                return@idle
            }
            val refused = changes.mapNotNull {
                Changes.submit(
                    context,
                    ChangeKinds.SETTING,
                    SettingChange(it.key, it.value),
                    SettingChange.serializer(),
                    it.label,
                )
            }
            if (refused.isNotEmpty()) {
                actions.play(Sound.ERROR)
                return@idle
            }
            sheet.save.done(R.string.saved)
            actions.play(Sound.SUCCESS)
            Handler(Looper.getMainLooper()).postDelayed({
                sheet.dismiss()
                actions.toast(context.getString(R.string.toast_setting_sent))
                actions.refresh()
            }, CLOSE_MS)
        }
        sheet.show()
    }
}
