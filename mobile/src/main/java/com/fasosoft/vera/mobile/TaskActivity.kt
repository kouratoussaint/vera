package com.fasosoft.vera.mobile

import android.content.Intent
import android.os.Bundle
import com.fasosoft.vera.core.sync.ChangeKinds
import com.fasosoft.vera.core.sync.MaintenanceDoneChange
import com.fasosoft.vera.core.sync.ScheduleChange
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.core.sync.TaskData
import com.fasosoft.vera.mobile.changes.ChangeQueue
import com.fasosoft.vera.mobile.changes.Pending
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.DoneLine
import com.fasosoft.vera.mobile.data.FollowView
import com.fasosoft.vera.mobile.data.TaskHistory
import com.fasosoft.vera.mobile.data.Tone
import com.fasosoft.vera.mobile.data.Words
import com.fasosoft.vera.mobile.databinding.ActivityTaskBinding
import com.fasosoft.vera.mobile.databinding.ItemInfoBinding
import com.fasosoft.vera.mobile.motion.Motion
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.screens.Line
import com.fasosoft.vera.mobile.screens.Rows
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.sound.SoundPlayer
import com.fasosoft.vera.mobile.ui.GlowDrawable
import com.fasosoft.vera.mobile.ui.PrimaryButton
import com.fasosoft.vera.mobile.ui.Tones
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Un entretien (maquette MobileEntretien, lot M2) : usure, prochaine échéance, intervalle, dernière
 * fois et ce qui attend d'être envoyé. « Fait » et « Échéance » ouvrent une fenêtre ([TaskSheets]) ;
 * le changement part dans la file (protocole 4) et Vera l'applique à l'arrêt.
 */
class TaskActivity : VeraActivity() {
    private lateinit var binding: ActivityTaskBinding
    internal lateinit var sounds: SoundPlayer
    internal lateinit var task: TaskData

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra(EXTRA_TASK)
        val found = SyncRead.tasks(CopyStore.copy(this)).firstOrNull { it.id == id }
        if (found == null) {
            finish()
            return
        }
        task = found
        binding = ActivityTaskBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.background = GlowDrawable(this)
        sounds = SoundPlayer(this)
        binding.taskTitle.text = task.name
        binding.back.setOnClickListener {
            sounds.play(Sound.TAP)
            finish()
        }
        binding.schedule.setOnClickListener { TaskSheets.schedule(this) }
        PrimaryButton(binding.done).idle(R.drawable.ic_vm_done_bold, R.string.task_done) { TaskSheets.done(this) }
        render()
        listOf(binding.ringCard, binding.infoCard, binding.history.root).forEachIndexed { i, card -> card.rise(i) }
        if (savedInstanceState == null && Motion.enabled(this)) {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.vm_enter_right, R.anim.vm_stay)
        }
    }

    override fun finish() {
        super.finish()
        if (Motion.enabled(this)) {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.vm_stay, R.anim.vm_leave_right)
        }
    }

    /** Un changement vient d'entrer dans la file : on le montre, et l'écran d'avant le saura. */
    internal fun sent(message: Int) {
        setResult(RESULT_OK, Intent().putExtra(FuelEntryActivity.EXTRA_MESSAGE, getString(message)))
        render()
    }

    private fun render() {
        val line = FollowView.task(task)
        val wear = (task.wear ?: 0.0).coerceIn(0.0, 1.0)
        binding.wearRing.show(
            (wear * PERCENT).roundToInt(),
            Tones.color(
                if (line.tone ==
                    Tone.ACCENT
                ) {
                    Tone.ACCENT
                } else {
                    line.tone
                },
            ),
        )
        binding.wearText.text = "${(wear * PERCENT).roundToInt()} %"
        binding.dueText.text = line.text
        Tones.text(binding.dueText, if (line.tone == Tone.ACCENT) Tone.NEUTRAL else line.tone)
        binding.dueSub.text = TaskWords.dueSub(task)
        val pending = ChangeQueue.open(this)
        val schedule = Pending.of(pending, ChangeKinds.SCHEDULE, ScheduleChange.serializer())
            .lastOrNull { it.second.taskId == task.id }?.second
        binding.infoCard.removeAllViews()
        info(
            R.string.task_interval,
            TaskWords.interval(
                schedule?.intervalKm ?: task.intervalKm,
                schedule?.intervalMonths ?: task.intervalMonths,
            ),
            schedule != null,
        )
        info(R.string.task_last, TaskWords.last(task), pending = false)
        history(pending.let { Pending.of(it, ChangeKinds.MAINTENANCE_DONE, MaintenanceDoneChange.serializer()) })
    }

    private fun info(label: Int, value: String, pending: Boolean) {
        val row = ItemInfoBinding.inflate(layoutInflater, binding.infoCard, true)
        row.infoLabel.setText(label)
        row.infoValue.text = if (pending) getString(R.string.pending_value, value) else value
        if (pending) Tones.text(row.infoValue, Tone.WARNING)
    }

    private fun history(done: List<Pair<com.fasosoft.vera.mobile.changes.PendingChange, MaintenanceDoneChange>>) {
        val rows = binding.history.cardRows
        rows.removeAllViews()
        binding.history.cardTitle.setText(R.string.task_history)
        done.filter { it.second.taskId == task.id }.forEach { (_, change) ->
            Rows.line(
                rows,
                layoutInflater,
                Line(
                    R.drawable.ic_vm_pending,
                    Tone.WARNING,
                    TaskWords.moment(change.date, change.km),
                    getString(R.string.pending_state),
                ),
            )
        }
        // 0.22 : toutes les fois envoyées par Vera 0.82 (planche MobileRechercheHistorique), sinon la dernière
        val lines = TaskHistory.lines(task)
        val today = LocalDate.now()
        lines.forEach { line ->
            val gap = TaskHistory.gap(line).ifEmpty { getString(R.string.task_from_vera) }
            Rows.line(
                rows,
                layoutInflater,
                Line(R.drawable.ic_vm_done, Tone.POSITIVE, TaskHistory.title(line, today), gap),
            )
        }
        if (rows.childCount == 0) Rows.note(rows, R.string.task_no_history)
        summary(lines)
    }

    /** « Faite 4 fois · en moyenne tous les 9 600 km et 7 mois », dès deux fois connues. */
    private fun summary(lines: List<DoneLine>) {
        val (km, months) = TaskHistory.average(lines)
        val every = listOfNotNull(
            km?.let {
                "${Words.thousands(it)} km"
            },
            months?.let { "$it mois" },
        ).joinToString(" et ")
        binding.history.cardTitle.text = if (lines.size < 2 || every.isEmpty()) {
            getString(R.string.task_history)
        } else {
            getString(R.string.task_history_summary, lines.size, every)
        }
    }

    companion object {
        const val EXTRA_TASK = "tache"
        private const val PERCENT = 100.0
    }
}

/** Les mots de l'écran d'un entretien. */
internal object TaskWords {
    fun interval(km: Int?, months: Int?): String = listOfNotNull(
        km?.let { "${Words.thousands(it)} km" },
        months?.let { "$it mois" },
    ).joinToString(" ou ").ifEmpty { "—" }

    fun last(task: TaskData): String = moment(task.lastDate, task.lastKm).ifEmpty { "—" }

    /** « 10 sept. · 144 560 km ». */
    fun moment(date: String?, km: Int?): String = listOfNotNull(
        Words.date(date)?.let(Words::dayMonth),
        km?.let { "${Words.thousands(it)} km" },
    ).joinToString(" · ")

    /** « vers 158 330 km ou le 10 mars ». */
    fun dueSub(task: TaskData): String {
        val parts = listOfNotNull(
            task.dueKm?.let { "${Words.thousands(it)} km" },
            Words.date(task.dueDate)?.let { "le ${Words.dayMonth(it)}" },
        )
        return if (parts.isEmpty()) "" else "vers " + parts.joinToString(" ou ")
    }
}
