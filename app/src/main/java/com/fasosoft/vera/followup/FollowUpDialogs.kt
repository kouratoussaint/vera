package com.fasosoft.vera.followup

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.widget.EditText
import com.fasosoft.vera.R
import com.fasosoft.vera.databinding.DialogNumberBinding
import com.fasosoft.vera.databinding.DialogTaskBinding
import com.fasosoft.vera.feature.followup.MaintenanceTask
import com.fasosoft.vera.ui.TypingGuard
import com.fasosoft.vera.ui.VeraActivity
import java.time.LocalDate

/** Fenêtres de saisie de l'écran Suivi. */
class FollowUpDialogs(private val activity: VeraActivity, private val texts: FollowUpTexts) {

    fun confirmDone(task: MaintenanceTask, km: Int?, onConfirm: () -> Unit) {
        val message = km?.let { activity.getString(R.string.follow_up_done_confirm_km, task.name, texts.km(it)) }
            ?: activity.getString(R.string.follow_up_done_confirm, task.name)
        AlertDialog.Builder(activity)
            .setMessage(message)
            .setPositiveButton(R.string.follow_up_record) { _, _ -> onConfirm() }
            .setNegativeButton(R.string.follow_up_cancel, null)
            .show()
    }

    fun odometer(current: Int?, onSave: (Int) -> Unit) {
        val view = DialogNumberBinding.inflate(activity.layoutInflater)
        current?.let { view.number.setText(it.toString()) }
        val builder = AlertDialog.Builder(activity)
            .setTitle(R.string.follow_up_odometer_dialog)
            .setView(view.root)
            .setPositiveButton(R.string.follow_up_save) { _, _ ->
                view.number.number()?.takeIf { it in 1..MAX_KM }?.let(onSave)
            }
            .setNegativeButton(R.string.follow_up_cancel, null)
        TypingGuard.show(activity, builder)
    }

    fun task(task: MaintenanceTask, onSave: (MaintenanceTask) -> Unit) {
        val view = DialogTaskBinding.inflate(activity.layoutInflater)
        var lastDate = task.lastDate
        task.intervalKm?.let { view.intervalKm.setText(it.toString()) }
        task.intervalMonths?.let { view.intervalMonths.setText(it.toString()) }
        task.lastKm?.let { view.lastKm.setText(it.toString()) }
        fun showDate() {
            view.lastDate.text = lastDate?.let { activity.getString(R.string.follow_up_last_date, texts.date(it)) }
                ?: activity.getString(R.string.follow_up_last_date_unknown)
        }
        showDate()
        view.lastDate.setOnClickListener {
            date(lastDate) {
                lastDate = it
                showDate()
            }
        }
        val builder = AlertDialog.Builder(activity)
            .setTitle(task.name)
            .setView(view.root)
            .setPositiveButton(R.string.follow_up_save) { _, _ ->
                onSave(
                    task.copy(
                        intervalKm = view.intervalKm.number()?.takeIf { it in 1..MAX_KM },
                        intervalMonths = view.intervalMonths.number()?.takeIf { it in 1..MAX_MONTHS },
                        lastKm = view.lastKm.number()?.takeIf { it in 0..MAX_KM },
                        lastDate = lastDate,
                    ),
                )
            }
            .setNegativeButton(R.string.follow_up_cancel, null)
        TypingGuard.show(activity, builder)
    }

    fun date(initial: LocalDate?, onPicked: (LocalDate) -> Unit) {
        val start = initial ?: LocalDate.now()
        DatePickerDialog(
            activity,
            { _, year, month, day -> onPicked(LocalDate.of(year, month + 1, day)) },
            start.year,
            start.monthValue - 1,
            start.dayOfMonth,
        ).show()
    }

    private fun EditText.number(): Int? = text.toString().trim().toIntOrNull()

    private companion object {
        const val MAX_KM = 2_000_000
        const val MAX_MONTHS = 240
    }
}
