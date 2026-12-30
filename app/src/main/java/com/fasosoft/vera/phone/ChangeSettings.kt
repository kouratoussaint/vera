package com.fasosoft.vera.phone

import android.content.Context
import com.fasosoft.vera.core.sync.ChangeStates
import com.fasosoft.vera.core.sync.SettingChange
import com.fasosoft.vera.core.sync.SettingKeys
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.followup.renameDriver
import com.fasosoft.vera.feature.launcher.FreeLayout
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.VeraTheme
import com.fasosoft.vera.ui.VoiceScreens
import com.fasosoft.vera.vehicle.Garages
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int

/** v0.71 : un réglage de la liste blanche ([SettingKeys]) venu du téléphone, avec les bornes de Vera. */
internal object ChangeSettings {
    fun apply(context: Context, change: SettingChange): String? {
        val key = change.key
        val value = change.value as? JsonPrimitive
        return when {
            !SettingKeys.allowed(key) -> ChangeStates.FORBIDDEN
            key == SettingKeys.FREE_LAYOUT -> {
                VeraPreferences(context).freeLayout = value?.takeIf { it.isString }?.content
                    ?.let { FreeLayout.encode(FreeLayout.decode(it)) }
                VoiceScreens.refreshAll()
                null
            }
            value == null -> ChangeStates.INVALID
            key in SettingKeys.VEHICLE_LOOK -> VehicleLookChange.apply(key, value)
            key.startsWith(
                SettingKeys.ANNOUNCE,
            ) -> announce(context, key.removePrefix(SettingKeys.ANNOUNCE), value.boolean)
            key.startsWith(SettingKeys.SPEED_LIMIT) || key.startsWith("speed.") -> speed(key, value)
            else -> named(key, value.content)
        }
    }

    private fun named(key: String, text: String): String? = when (key) {
        SettingKeys.THEME -> VeraTheme.entries.firstOrNull { it.name == text }
            ?.let { VeraState.updateTheme(it) }
            .let { if (it == null) ChangeStates.INVALID else null }
        SettingKeys.DRIVER_NAME -> Garages.update { it.renameDriver(it.activeDriverId, text) }.let { null }
        SettingKeys.VEHICLE_NAME -> Garages.update { it.renameVehicle(it.activeVehicleId, text) }.let { null }
        else -> ChangeStates.FORBIDDEN
    }

    private fun speed(key: String, value: JsonPrimitive): String? {
        val settings = VeraState.speedSettings.value
        val profile = key.removePrefix(SettingKeys.SPEED_LIMIT).takeIf { key.startsWith(SettingKeys.SPEED_LIMIT) }
        val known = profile == null || settings.profiles.any { it.id == profile }
        val activeKnown = key != SettingKeys.SPEED_PROFILE || settings.profiles.any { it.id == value.content }
        if (!known || !activeKnown) return ChangeStates.UNKNOWN
        VeraState.updateSpeedSettings {
            when (key) {
                SettingKeys.SPEED_ENABLED -> it.withEnabled(value.boolean)
                SettingKeys.SPEED_PROFILE -> it.withActiveProfile(value.content)
                SettingKeys.SPEED_TOLERANCE -> it.withTolerance(value.int)
                SettingKeys.SPEED_DELAY -> it.withDelay(value.int)
                SettingKeys.SPEED_REMINDER -> it.withReminder(value.int)
                else -> it.withLimit(profile.orEmpty(), value.int)
            }
        }
        return null
    }

    private fun announce(context: Context, name: String, on: Boolean): String? {
        val preferences = VeraPreferences(context)
        when (name) {
            "appels" -> preferences.announceCalls = on
            "clim" -> preferences.announceAir = on
            "bilan" -> preferences.tripReportAuto = on
            "controles" -> preferences.checksReminder = on
            "ceinture" -> preferences.seatbeltReminder = on
            else -> preferences.breakReminder = on
        }
        return null
    }
}
