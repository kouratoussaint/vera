package com.fasosoft.vera.mobile.ui

import android.app.DatePickerDialog
import android.view.ViewGroup
import androidx.annotation.StringRes
import com.fasosoft.vera.mobile.data.Words
import java.time.LocalDate

/**
 * Champ de date : touché, il ouvre le calendrier d'Android. Affiche « Aujourd'hui, 12 déc. » ou
 * « 8 déc. 2026 ». [latest] borne le choix (rien après demain pour un entretien fait).
 */
internal class DateField(parent: ViewGroup, @StringRes label: Int, start: LocalDate?, private val latest: LocalDate?) {
    private val field = Field.add(parent, label, "", Field.Companion.Kind.TEXT)
    var date: LocalDate? = start
        private set

    init {
        show()
        field.clickOnly(::pick)
    }

    private fun pick() {
        val shown = date ?: LocalDate.now()
        val dialog = DatePickerDialog(
            field.view.context,
            { _, year, month, day ->
                date = LocalDate.of(year, month + 1, day)
                show()
            },
            shown.year,
            shown.monthValue - 1,
            shown.dayOfMonth,
        )
        latest?.let { dialog.datePicker.maxDate = it.toEpochDay() * DAY_MS }
        dialog.show()
    }

    private fun show() {
        val today = LocalDate.now()
        field.text = when (val d = date) {
            null -> "—"
            today -> "Aujourd’hui, ${Words.dayMonth(d)}"
            today.minusDays(1) -> "Hier, ${Words.dayMonth(d)}"
            else -> "${Words.dayMonth(d)} ${d.year}"
        }
    }

    fun clear() {
        date = null
        show()
    }

    private companion object {
        const val DAY_MS = 86_400_000L
    }
}
