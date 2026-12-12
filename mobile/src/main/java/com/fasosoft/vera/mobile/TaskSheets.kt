package com.fasosoft.vera.mobile

import com.fasosoft.vera.core.sync.ChangeKinds
import com.fasosoft.vera.core.sync.MaintenanceDoneChange
import com.fasosoft.vera.core.sync.ScheduleChange
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.changes.Changes
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.Words
import com.fasosoft.vera.mobile.databinding.ViewNoteBinding
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.DateField
import com.fasosoft.vera.mobile.ui.Field
import com.fasosoft.vera.mobile.ui.Haptics
import com.fasosoft.vera.mobile.ui.Sheet
import java.time.LocalDate

/**
 * Fenêtres d'un entretien (maquette MobileEntretien) : « fait » (date et compteur) et « Échéance »
 * (intervalle en km et en mois). Bornes de Vera : 1 à 200 000 km, 1 à 120 mois, date au plus tard demain.
 */
internal object TaskSheets {
    private const val MAX_KM = 200_000.0
    private const val MAX_MONTHS = 120.0
    private const val MAX_ODOMETER = 2_000_000.0
    private const val CLOSE_MS = 700L

    fun done(screen: TaskActivity) {
        screen.sounds.play(Sound.SHEET)
        val task = screen.task
        val sheet = Sheet(screen, screen.getString(R.string.task_done_title, task.name))
        val date = DateField(sheet.content, R.string.task_date, LocalDate.now(), LocalDate.now().plusDays(1))
        val km = Field.add(sheet.content, R.string.fill_km, "km", Field.Companion.Kind.WHOLE)
        SyncRead.vehicle(CopyStore.copy(screen))?.odometerKm?.let { km.text = Words.thousands(it) }
        ViewNoteBinding.inflate(screen.layoutInflater, sheet.content, true).noteText.setText(R.string.task_note)
        sheet.save.idle(R.drawable.ic_vm_done_bold, R.string.task_save) {
            val reading = km.number()?.takeIf { it >= 0 && it <= MAX_ODOMETER }
            km.error(if (km.text.isNotBlank() && reading == null) "Kilométrage du compteur, en km" else null)
            val day = date.date
            if (day != null && (km.text.isBlank() || reading != null)) {
                val change = MaintenanceDoneChange(task.id, day.toString(), reading?.toInt())
                val label = screen.getString(R.string.label_done, task.name)
                send(
                    screen,
                    sheet,
                    Changes.submit(
                        screen,
                        ChangeKinds.MAINTENANCE_DONE,
                        change,
                        MaintenanceDoneChange.serializer(),
                        label,
                    ),
                    R.string.toast_done_sent,
                )
            } else {
                screen.sounds.play(Sound.ERROR)
            }
        }
        sheet.show()
    }

    fun schedule(screen: TaskActivity) {
        screen.sounds.play(Sound.SHEET)
        val task = screen.task
        val sheet = Sheet(screen, screen.getString(R.string.task_schedule_title, task.name))
        val km = Field.add(sheet.content, R.string.task_every_km, "km", Field.Companion.Kind.WHOLE)
        val months = Field.add(sheet.content, R.string.task_every_months, "mois", Field.Companion.Kind.WHOLE)
        task.intervalKm?.let { km.text = Words.thousands(it) }
        task.intervalMonths?.let { months.text = it.toString() }
        ViewNoteBinding.inflate(screen.layoutInflater, sheet.content, true).noteText.setText(R.string.task_note)
        sheet.save.idle(R.drawable.ic_vm_done_bold, R.string.task_save) {
            val k = km.number()?.takeIf { it in 1.0..MAX_KM }
            val m = months.number()?.takeIf { it in 1.0..MAX_MONTHS }
            km.error(if (km.text.isNotBlank() && k == null) "Entre 1 et 200 000 km" else null)
            months.error(if (months.text.isNotBlank() && m == null) "Entre 1 et 120 mois" else null)
            val ok =
                (k != null || m != null) && (km.text.isBlank() || k != null) && (months.text.isBlank() || m != null)
            if (ok) {
                val change = ScheduleChange(task.id, k?.toInt(), m?.toInt())
                val label = screen.getString(R.string.label_schedule, task.name)
                send(
                    screen,
                    sheet,
                    Changes.submit(screen, ChangeKinds.SCHEDULE, change, ScheduleChange.serializer(), label),
                    R.string.toast_schedule_sent,
                )
            } else {
                screen.sounds.play(Sound.ERROR)
            }
        }
        sheet.show()
    }

    /** Dans la file : bouton vert, son de réussite, la fenêtre se ferme ; refusé : son d'échec. */
    private fun send(screen: TaskActivity, sheet: Sheet, refused: String?, message: Int) {
        if (refused != null) {
            screen.sounds.play(Sound.ERROR)
            return
        }
        sheet.save.done(R.string.saved)
        screen.sounds.play(Sound.SUCCESS)
        Haptics.success(screen.window.decorView)
        screen.sent(message)
        screen.window.decorView.postDelayed({ sheet.dismiss() }, CLOSE_MS)
    }
}
