package com.fasosoft.vera.mobile.car

import android.content.Context
import com.fasosoft.vera.core.sync.SettingKeys
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.core.sync.VehicleData
import com.fasosoft.vera.mobile.changes.ChangeQueue
import com.fasosoft.vera.mobile.changes.Pending
import com.fasosoft.vera.mobile.data.CopyStore
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * Dev Vera Mobile, Vera Mobile 0.16 (planche MobileVoitureVera) : ce que Vera 0.78 garde du véhicule
 * actif (marque, modèle, année, carrosserie, couleur), lu dans la copie puis recouvert par les
 * changements encore en attente ; [pending] : l'une de ces valeurs attend la voiture à l'arrêt.
 */
internal data class VeraCar(
    val make: String? = null,
    val model: String? = null,
    val year: Int? = null,
    val body: CarShape? = null,
    val color: CarColor? = null,
    val pending: Boolean = false,
) {
    /** « Toyota Corolla LE », ou null. */
    val title: String? get() = listOfNotNull(make, model).joinToString(" ").takeIf { it.isNotBlank() }

    /** « Toyota Corolla LE · 2014 », « 2014 », ou null. */
    val full: String? get() = listOfNotNull(title, year?.toString()).joinToString(" · ").takeIf { it.isNotBlank() }

    /** Les réglages `vehicle.*` à envoyer pour passer de [from] à cette voiture (`null` efface). */
    fun changesFrom(from: VeraCar): List<Pair<String, JsonElement>> = listOfNotNull(
        text(SettingKeys.VEHICLE_MAKE, from.make, make),
        text(SettingKeys.VEHICLE_MODEL, from.model, model),
        (SettingKeys.VEHICLE_YEAR to (year?.let(::JsonPrimitive) ?: JsonNull)).takeIf { year != from.year },
        text(SettingKeys.VEHICLE_BODY, from.body?.name, body?.name),
        text(SettingKeys.VEHICLE_COLOR, from.color?.name, color?.name),
    )

    companion object {
        /** La voiture du véhicule actif d'après [vehicle], recouverte par les réglages demandés [asked]. */
        fun of(vehicle: VehicleData?, asked: Map<String, JsonElement>): VeraCar {
            fun value(key: String, current: String?): String? =
                if (key in asked) (asked[key] as? JsonPrimitive)?.takeIf { it.isString }?.content else current
            val year = if (SettingKeys.VEHICLE_YEAR in asked) {
                (asked[SettingKeys.VEHICLE_YEAR] as? JsonPrimitive)?.takeUnless { it is JsonNull }?.intOrNull
            } else {
                vehicle?.year
            }
            return VeraCar(
                make = value(SettingKeys.VEHICLE_MAKE, vehicle?.make),
                model = value(SettingKeys.VEHICLE_MODEL, vehicle?.model),
                year = year,
                body = CarShape.of(value(SettingKeys.VEHICLE_BODY, vehicle?.body)),
                color = CarColor.entries.firstOrNull { it.name == value(SettingKeys.VEHICLE_COLOR, vehicle?.color) },
                pending = asked.keys.any { it in SettingKeys.VEHICLE_LOOK },
            )
        }

        /** La voiture de la copie de Vera et des changements en attente de ce téléphone. */
        fun read(context: Context): VeraCar =
            of(SyncRead.vehicle(CopyStore.copy(context)), Pending.settings(ChangeQueue.open(context)))

        private fun text(key: String, from: String?, to: String?): Pair<String, JsonElement>? =
            (key to (to?.let(::JsonPrimitive) ?: JsonNull)).takeIf { from != to }
    }
}
