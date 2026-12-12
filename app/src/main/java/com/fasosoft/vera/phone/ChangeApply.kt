package com.fasosoft.vera.phone

import android.content.Context
import com.fasosoft.vera.core.sync.ChangeCheck
import com.fasosoft.vera.core.sync.ChangeEntry
import com.fasosoft.vera.core.sync.ChangeKinds
import com.fasosoft.vera.core.sync.ChangeStates
import com.fasosoft.vera.core.sync.CheckDoneChange
import com.fasosoft.vera.core.sync.FuelEntryChange
import com.fasosoft.vera.core.sync.MaintenanceDoneChange
import com.fasosoft.vera.core.sync.PaperChange
import com.fasosoft.vera.core.sync.ScheduleChange
import com.fasosoft.vera.core.sync.SettingChange
import com.fasosoft.vera.core.sync.SyncMessage
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.followup.FuelFill
import com.fasosoft.vera.service.VeraState
import java.time.LocalDate

/**
 * v0.71 (protocole 4, ADR 0044) : application d'un changement venu du téléphone, à l'arrêt. Vera fait
 * foi : si ce que le téléphone avait vu a changé entre-temps, ou si le plein existe déjà, c'est un
 * conflit. Renvoie le motif du refus, ou rien quand c'est appliqué.
 */
internal object ChangeApply {
    fun apply(context: Context, entry: ChangeEntry): String? {
        val change = entry.change
        val followUp = VeraState.followUp.snapshot.value?.followUp ?: FollowUp()
        if (conflict(context, change)) return ChangeStates.CONFLICT
        return when (change.kind) {
            ChangeKinds.FUEL_ENTRY -> fuel(followUp, ChangeCheck.read(change, FuelEntryChange.serializer()))
            ChangeKinds.MAINTENANCE_DONE -> ChangeCheck.read(change, MaintenanceDoneChange.serializer()).let { done ->
                known(followUp.tasks.any { it.id == done.taskId }) {
                    VeraState.followUp.recordDone(done.taskId, done.km, LocalDate.parse(done.date))
                }
            }
            ChangeKinds.SCHEDULE -> schedule(followUp, ChangeCheck.read(change, ScheduleChange.serializer()))
            ChangeKinds.CHECK_DONE -> ChangeCheck.read(change, CheckDoneChange.serializer()).let { checks ->
                val preferences = VeraPreferences(context)
                preferences.checksDone = LocalDate.parse(checks.date)
                preferences.checksProblems = checks.problems
                null
            }
            ChangeKinds.PAPER -> ChangeCheck.read(change, PaperChange.serializer()).let { paper ->
                known(followUp.deadlines.any { it.id == paper.paperId }) {
                    VeraState.followUp.setDeadline(paper.paperId, paper.dueDate?.let(LocalDate::parse))
                }
            }
            ChangeKinds.SETTING -> ChangeSettings.apply(context, ChangeCheck.read(change, SettingChange.serializer()))
            else -> ChangeStates.UNKNOWN
        }
    }

    /** L'élément que le téléphone avait vu ([SyncMessage.Change.basis]) a changé sur Vera. */
    private fun conflict(context: Context, change: SyncMessage.Change): Boolean {
        val basis = change.basis
        val id = ChangeCheck.basisItem(change)
        if (basis == null || id == null) return false
        val item = PhoneData.read(context, places = false).sections(false).values.flatten().firstOrNull { it.id == id }
        return item == null || ChangeCheck.basisOf(item) != basis
    }

    /** Intervalles d'un entretien ; un intervalle absent reste celui de Vera. */
    private fun schedule(followUp: FollowUp, schedule: ScheduleChange): String? {
        val task = followUp.tasks.firstOrNull { it.id == schedule.taskId } ?: return ChangeStates.UNKNOWN
        VeraState.followUp.updateTask(
            task.copy(
                intervalKm = schedule.intervalKm ?: task.intervalKm,
                intervalMonths = schedule.intervalMonths ?: task.intervalMonths,
            ),
        )
        return null
    }

    /** Un plein déjà noté (même jour, compteur et litres) n'est pas ajouté deux fois. */
    private fun fuel(followUp: FollowUp, entry: FuelEntryChange): String? {
        val date = LocalDate.parse(entry.date)
        if (followUp.fuel.any { it.date == date && it.km == entry.km && it.liters == entry.liters }) {
            return ChangeStates.CONFLICT
        }
        VeraState.followUp.addFuel(FuelFill(0, date, entry.km, entry.liters, entry.amount, entry.full))
        return null
    }

    private inline fun known(exists: Boolean, action: () -> Unit): String? {
        if (!exists) return ChangeStates.UNKNOWN
        action()
        return null
    }
}
