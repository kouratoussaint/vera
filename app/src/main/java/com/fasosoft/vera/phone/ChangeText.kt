package com.fasosoft.vera.phone

import android.content.Context
import com.fasosoft.vera.R
import com.fasosoft.vera.core.sync.ChangeCheck
import com.fasosoft.vera.core.sync.ChangeEntry
import com.fasosoft.vera.core.sync.ChangeKinds
import com.fasosoft.vera.core.sync.ChangeStates
import com.fasosoft.vera.core.sync.FuelEntryChange
import com.fasosoft.vera.core.sync.MaintenanceDoneChange
import com.fasosoft.vera.core.sync.PaperChange
import com.fasosoft.vera.core.sync.ScheduleChange
import com.fasosoft.vera.core.sync.SettingChange
import com.fasosoft.vera.core.sync.SettingKeys
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.VeraTheme
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

private val TIME = DateTimeFormatter.ofPattern("HH:mm")

/** v0.71 : un changement reçu d'un téléphone à l'écran (« Plein 38 L · 32 300 F », « appliqué 18:40 »). */
internal object ChangeText {
    private val numbers = NumberFormat.getNumberInstance(Locale.FRENCH)

    fun label(context: Context, entry: ChangeEntry): String = runCatching {
        val change = entry.change
        when (change.kind) {
            ChangeKinds.FUEL_ENTRY -> ChangeCheck.read(change, FuelEntryChange.serializer()).let {
                val liters = numbers.format(it.liters)
                it.amount?.let { amount ->
                    context.getString(R.string.change_fuel_amount, liters, numbers.format(amount))
                }
                    ?: context.getString(R.string.change_fuel, liters)
            }
            ChangeKinds.MAINTENANCE_DONE -> context.getString(
                R.string.change_done,
                task(ChangeCheck.read(change, MaintenanceDoneChange.serializer()).taskId),
            )
            ChangeKinds.SCHEDULE ->
                context.getString(
                    R.string.change_schedule,
                    task(ChangeCheck.read(change, ScheduleChange.serializer()).taskId),
                )
            ChangeKinds.CHECK_DONE -> context.getString(R.string.change_checks)
            ChangeKinds.PAPER -> context.getString(
                R.string.change_paper,
                paper(ChangeCheck.read(change, PaperChange.serializer()).paperId),
            )
            ChangeKinds.SETTING -> setting(context, ChangeCheck.read(change, SettingChange.serializer()))
            else -> context.getString(R.string.change_other)
        }
    }.getOrElse { context.getString(R.string.change_other) }

    fun state(context: Context, entry: ChangeEntry): String = when (entry.state) {
        ChangeStates.APPLIED -> context.getString(
            R.string.change_applied,
            Instant.ofEpochMilli(entry.at ?: entry.receivedAt).atZone(ZoneId.systemDefault()).format(TIME),
        )
        ChangeStates.QUEUED -> context.getString(R.string.change_waiting)
        else -> context.getString(
            if (entry.reason == ChangeStates.CONFLICT) R.string.change_refused_conflict else R.string.change_refused,
        )
    }

    private fun setting(context: Context, change: SettingChange): String {
        val value = change.value as? JsonPrimitive
        return when {
            change.key.startsWith(SettingKeys.SPEED_LIMIT) -> {
                val id = change.key.removePrefix(SettingKeys.SPEED_LIMIT)
                val name = VeraState.speedSettings.value.profiles.firstOrNull { it.id == id }?.name ?: id
                context.getString(R.string.change_limit, name, value?.content.orEmpty())
            }
            change.key == SettingKeys.THEME -> context.getString(
                R.string.change_theme,
                VeraTheme.entries.firstOrNull {
                    it.name == value?.content
                }?.let { context.getString(it.label) }.orEmpty(),
            )
            change.key.startsWith(SettingKeys.ANNOUNCE) -> context.getString(
                R.string.change_announce,
                change.key.removePrefix(SettingKeys.ANNOUNCE),
                context.getString(if (value?.booleanOrNull == true) R.string.change_yes else R.string.change_no),
            )
            change.key == SettingKeys.DRIVER_NAME -> context.getString(R.string.change_driver)
            change.key == SettingKeys.VEHICLE_NAME -> context.getString(R.string.change_vehicle)
            change.key == SettingKeys.FREE_LAYOUT -> context.getString(R.string.change_layout)
            change.key.startsWith("speed.") -> context.getString(R.string.change_speed)
            else -> context.getString(R.string.change_setting_other)
        }
    }

    private fun task(id: String) =
        VeraState.followUp.snapshot.value?.followUp?.tasks?.firstOrNull { it.id == id }?.name ?: id

    private fun paper(id: String) =
        VeraState.followUp.snapshot.value?.followUp?.deadlines?.firstOrNull { it.id == id }?.name ?: id
}
