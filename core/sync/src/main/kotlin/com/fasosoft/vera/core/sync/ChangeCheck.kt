package com.fasosoft.vera.core.sync

import java.time.LocalDate
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonPrimitive

/**
 * Vérification d'un changement à sa réception (protocole 4) : type connu, contenu lisible, valeurs
 * possibles, réglage de la liste blanche. Renvoie le motif du refus ([ChangeStates]) ou rien.
 */
object ChangeCheck {

    fun validate(change: SyncMessage.Change, today: LocalDate): String? = try {
        when (change.kind) {
            ChangeKinds.FUEL_ENTRY -> ok(ChangeRules.fuel(read(change, FuelEntryChange.serializer()), today))
            ChangeKinds.MAINTENANCE_DONE -> ok(
                ChangeRules.done(read(change, MaintenanceDoneChange.serializer()), today),
            )
            ChangeKinds.SCHEDULE -> ok(ChangeRules.schedule(read(change, ScheduleChange.serializer())))
            ChangeKinds.CHECK_DONE -> ok(ChangeRules.checks(read(change, CheckDoneChange.serializer()), today))
            ChangeKinds.PAPER -> ok(ChangeRules.paper(read(change, PaperChange.serializer())))
            ChangeKinds.SETTING -> setting(read(change, SettingChange.serializer()))
            else -> ChangeStates.UNKNOWN
        }
    } catch (_: SerializationException) {
        ChangeStates.INVALID
    } catch (_: IllegalArgumentException) {
        ChangeStates.INVALID
    }

    /** Élément des données (protocole 3) dont dépend le changement, pour [SyncMessage.Change.basis]. */
    fun basisItem(change: SyncMessage.Change): String? = runCatching {
        when (change.kind) {
            ChangeKinds.MAINTENANCE_DONE -> SyncSections.TASK + read(change, MaintenanceDoneChange.serializer()).taskId
            ChangeKinds.SCHEDULE -> SyncSections.TASK + read(change, ScheduleChange.serializer()).taskId
            ChangeKinds.PAPER -> SyncSections.PAPER + read(change, PaperChange.serializer()).paperId
            ChangeKinds.CHECK_DONE -> SyncSections.CHECKS
            ChangeKinds.SETTING -> SyncSections.SETTINGS
            else -> null
        }
    }.getOrNull()

    /**
     * Empreinte de ce qui compte pour un conflit dans [item] : pour un entretien, la dernière fois et
     * les intervalles (pas le reste en km, qui bouge en roulant) ; pour un papier, l'échéance ; pour les
     * contrôles, la dernière fois et les points ; pour les réglages, tout.
     */
    fun basisOf(item: SyncItem): String {
        val key = when {
            item.id.startsWith(SyncSections.TASK) -> item.decode(TaskData.serializer())
                .let { "${it.lastKm}|${it.lastDate}|${it.intervalKm}|${it.intervalMonths}" }
            item.id.startsWith(SyncSections.PAPER) -> item.decode(PaperData.serializer()).dueDate.toString()
            item.id == SyncSections.CHECKS -> item.decode(ChecksData.serializer()).let {
                "${it.lastDone}|${it.problems}"
            }
            else -> return item.hash
        }
        return SyncHash.of(JsonPrimitive(key))
    }

    fun <T> read(change: SyncMessage.Change, serializer: KSerializer<T>): T =
        SyncHash.json.decodeFromJsonElement(serializer, change.payload)

    private fun setting(change: SettingChange) = when {
        !SettingKeys.allowed(change.key) -> ChangeStates.FORBIDDEN
        !SettingKeys.valid(change.key, change.value) -> ChangeStates.INVALID
        else -> null
    }

    private fun ok(valid: Boolean) = if (valid) null else ChangeStates.INVALID
}
