package com.fasosoft.vera.core.sync

import java.time.LocalDate

/** Bornes des changements venus du téléphone (protocole 4), utilisées par [ChangeCheck]. */
internal object ChangeRules {
    private const val MAX_KM = 2_000_000
    private const val MAX_LITERS = 300.0
    private const val MAX_AMOUNT = 2_000_000
    private const val MAX_INTERVAL_KM = 200_000
    private const val MAX_INTERVAL_MONTHS = 120
    private const val MAX_PROBLEMS = 10
    private const val MAX_TEXT = 40

    fun fuel(it: FuelEntryChange, today: LocalDate) = date(it.date, today) &&
        it.km in 0..MAX_KM &&
        it.liters > 0 &&
        it.liters <= MAX_LITERS &&
        (it.amount ?: 0) in 0..MAX_AMOUNT

    fun done(it: MaintenanceDoneChange, today: LocalDate) =
        date(it.date, today) && (it.km ?: 0) in 0..MAX_KM && text(it.taskId)

    fun schedule(it: ScheduleChange) = text(it.taskId) &&
        (it.intervalKm ?: 1) in 1..MAX_INTERVAL_KM &&
        (it.intervalMonths ?: 1) in 1..MAX_INTERVAL_MONTHS

    fun checks(it: CheckDoneChange, today: LocalDate) =
        date(it.date, today) && it.problems.size <= MAX_PROBLEMS && it.problems.all(::text)

    fun paper(it: PaperChange) = text(it.paperId) && (it.dueDate == null || parse(it.dueDate) != null)

    /** Date lisible, et pas plus tard que demain (fuseau du téléphone). */
    fun date(text: String, today: LocalDate) = parse(text)?.let { !it.isAfter(today.plusDays(1)) } ?: false

    fun parse(text: String): LocalDate? = runCatching { LocalDate.parse(text) }.getOrNull()

    fun text(value: String) = value.isNotBlank() && value.length <= MAX_TEXT
}
