package com.fasosoft.vera.mobile.screens

import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import com.fasosoft.vera.core.sync.ChangeKinds
import com.fasosoft.vera.core.sync.CheckDoneChange
import com.fasosoft.vera.core.sync.PhoneCopy
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.AppPrefs
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.changes.ChangeQueue
import com.fasosoft.vera.mobile.changes.Changes
import com.fasosoft.vera.mobile.changes.Pending
import com.fasosoft.vera.mobile.data.Tone
import com.fasosoft.vera.mobile.data.WeekChecks
import com.fasosoft.vera.mobile.data.Words
import com.fasosoft.vera.mobile.databinding.ItemCheckToggleBinding
import com.fasosoft.vera.mobile.databinding.ViewChecksBinding
import com.fasosoft.vera.mobile.databinding.ViewListCardBinding
import com.fasosoft.vera.mobile.motion.Feedback
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Icons
import com.fasosoft.vera.mobile.ui.Tones
import java.time.LocalDate

/**
 * Onglet Contrôles du suivi (maquette MobileSuiviOnglets, lot M2) : les cinq contrôles de la semaine à
 * cocher. Le dernier coché, « contrôles faits » part vers Vera (protocole 4, appliqué à l'arrêt). Puis
 * les points à régler notés dans Vera.
 */
internal object ChecksPage {
    private const val PER_CHECK = 20

    fun show(host: LinearLayout, inflater: LayoutInflater, copy: PhoneCopy, actions: ScreenActions) {
        val context = host.context
        val today = LocalDate.now()
        val checks = SyncRead.checks(copy)
        val sent = Pending.of(
            ChangeQueue.open(context),
            ChangeKinds.CHECK_DONE,
            CheckDoneChange.serializer(),
        ).isNotEmpty()
        val byVera = checks != null && !checks.due
        val prefs = AppPrefs(context)
        val ticked = if (byVera ||
            sent
        ) {
            WeekChecks.NAMES.toSet()
        } else {
            WeekChecks.ticked(prefs.checksWeek, prefs.checksDone, today)
        }
        status(
            ViewChecksBinding.inflate(inflater, host, true),
            ticked.size,
            if (byVera) checks?.lastDone else null,
            sent,
        )
        val list = ViewListCardBinding.inflate(inflater, host, true)
        list.cardTitle.setText(R.string.checks_list)
        Icons.lead(list.cardTitle, R.drawable.ic_vm_followup)
        WeekChecks.NAMES.forEach { name ->
            val row = ItemCheckToggleBinding.inflate(inflater, list.cardRows, true)
            row.checkName.text = name
            row.checkIcon.setImageResource(IconChoice.task(name))
            val on = name in ticked
            row.checkBox.isActivated = on
            row.checkMark.visibility = if (on) View.VISIBLE else View.INVISIBLE
            row.checkWhen.setText(
                when {
                    byVera -> R.string.check_done_vera
                    sent -> R.string.pending_state
                    on -> R.string.check_ticked
                    else -> R.string.check_todo
                },
            )
            if (!byVera && !sent) row.root.setOnClickListener { toggle(name, ticked, actions, row) }
        }
        list.root.rise(1)
        problems(host, inflater, checks?.problems.orEmpty())
    }

    /** Anneau « 2/5 » et l'état de la semaine ; [doneByVera] : date des contrôles notés dans Vera. */
    private fun status(b: ViewChecksBinding, count: Int, doneByVera: String?, sent: Boolean) {
        val context = b.root.context
        val done = count == WeekChecks.NAMES.size
        b.checksRing.show(count * PER_CHECK, Tones.color(if (done) Tone.POSITIVE else Tone.ACCENT))
        b.checksCount.text = context.getString(R.string.checks_count, count, WeekChecks.NAMES.size)
        b.checksState.text = when {
            doneByVera != null -> context.getString(
                R.string.checks_done,
                Words.date(doneByVera)?.let(Words::dayMonth) ?: "",
            )
            sent -> context.getString(R.string.checks_sent)
            done -> context.getString(R.string.checks_all)
            else -> context.getString(R.string.checks_left, WeekChecks.NAMES.size - count)
        }
        b.root.rise(0)
    }

    private fun toggle(name: String, ticked: Set<String>, actions: ScreenActions, row: ItemCheckToggleBinding) {
        val context = row.root.context
        val prefs = AppPrefs(context)
        val today = LocalDate.now()
        val next = if (name in ticked) ticked - name else ticked + name
        prefs.checksWeek = WeekChecks.week(today)
        prefs.checksDone = next
        if (name !in ticked) Feedback.pop(row.checkMark)
        if (next.size < WeekChecks.NAMES.size) {
            actions.play(Sound.TAP)
            actions.refresh()
            return
        }
        val refused = Changes.submit(
            context,
            ChangeKinds.CHECK_DONE,
            CheckDoneChange(today.toString()),
            CheckDoneChange.serializer(),
            context.getString(R.string.label_checks),
        )
        actions.play(if (refused == null) Sound.SUCCESS else Sound.ERROR)
        if (refused == null) actions.toast(context.getString(R.string.toast_checks_sent))
        actions.refresh()
    }

    private fun problems(host: LinearLayout, inflater: LayoutInflater, problems: List<String>) {
        val card = ViewListCardBinding.inflate(inflater, host, true)
        card.cardTitle.setText(R.string.checks_problems)
        problems.forEach { Rows.line(card.cardRows, inflater, Line(R.drawable.ic_vm_alert, Tone.WARNING, it)) }
        if (problems.isEmpty()) Rows.note(card.cardRows, R.string.checks_no_problem)
        card.root.rise(2)
    }
}
