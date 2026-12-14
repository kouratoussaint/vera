package com.fasosoft.vera.mobile.screens

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import com.fasosoft.vera.core.sync.ChangeKinds
import com.fasosoft.vera.core.sync.MaintenanceDoneChange
import com.fasosoft.vera.core.sync.PaperChange
import com.fasosoft.vera.core.sync.PhoneCopy
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.TaskActivity
import com.fasosoft.vera.mobile.changes.ChangeQueue
import com.fasosoft.vera.mobile.changes.Pending
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.FollowView
import com.fasosoft.vera.mobile.data.Tone
import com.fasosoft.vera.mobile.databinding.ItemPaperBinding
import com.fasosoft.vera.mobile.databinding.ItemTaskBinding
import com.fasosoft.vera.mobile.databinding.ScreenFollowupBinding
import com.fasosoft.vera.mobile.databinding.ViewListCardBinding
import com.fasosoft.vera.mobile.motion.Easing
import com.fasosoft.vera.mobile.motion.enterScreen
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Icons
import com.fasosoft.vera.mobile.ui.Tab
import com.fasosoft.vera.mobile.ui.Tones
import java.time.LocalDate

/**
 * Suivi (maquettes MobileSuivi et MobileSuiviOnglets) : trois onglets, Entretiens (jauges
 * d'usure ; touché, un entretien s'ouvre : [com.fasosoft.vera.mobile.TaskActivity]), Papiers
 * (pastilles d'échéance ; touché, sa date : [PaperSheet]), Contrôles de la semaine à cocher
 * ([ChecksPage]). Ce qui est saisi part vers Vera (lot M2, protocole 4). Une icône par entretien,
 * papier et contrôle, d'après son nom ([IconChoice], 0.13).
 */
internal object FollowupScreen {
    private const val GAUGE_DELAY_MS = 200L
    private const val GAUGE_STEP_MS = 90L

    /** Onglet choisi, gardé tant que l'appli est ouverte. */
    private var chosen = 0

    fun create(inflater: LayoutInflater, parent: ViewGroup, actions: ScreenActions): View {
        if (!CopyStore.hasData(parent.context)) return EmptyScreen.create(inflater, parent, Tab.FOLLOWUP, actions)
        val b = ScreenFollowupBinding.inflate(inflater, parent, false)
        val context = parent.context
        b.header.headerTitle.setText(Tab.FOLLOWUP.label)
        LinkViews.header(b.header, actions)
        val names = listOf(
            R.string.follow_tasks,
            R.string.follow_papers,
            R.string.follow_checks,
        ).map(context::getString)
        b.segments.setItems(names, chosen)
        b.segments.onSelect = { index ->
            actions.play(Sound.NAV)
            val direction = Easing.direction(chosen, index)
            chosen = index
            page(b, inflater, direction, actions)
        }
        page(b, inflater, direction = 0, actions = actions)
        return b.root
    }

    private fun page(b: ScreenFollowupBinding, inflater: LayoutInflater, direction: Int, actions: ScreenActions) {
        val copy = CopyStore.copy(b.root.context)
        b.followContent.removeAllViews()
        when (chosen) {
            0 -> tasks(b.followContent, inflater, copy, actions)
            1 -> papers(b.followContent, inflater, copy, actions)
            else -> ChecksPage.show(b.followContent, inflater, copy, actions)
        }
        if (direction != 0) b.followContent.enterScreen(direction)
    }

    private fun tasks(host: LinearLayout, inflater: LayoutInflater, copy: PhoneCopy, actions: ScreenActions) {
        val context = host.context
        val card = card(host, inflater, R.string.follow_tasks, R.drawable.ic_vm_maintenance)
        val tasks = SyncRead.tasks(copy).sortedWith(FollowView.taskOrder)
        val done = Pending.of(
            ChangeQueue.open(context),
            ChangeKinds.MAINTENANCE_DONE,
            MaintenanceDoneChange.serializer(),
        )
            .map { it.second.taskId }.toSet()
        val lines = tasks.map(FollowView::task)
        lines.forEachIndexed { i, line ->
            val row = ItemTaskBinding.inflate(inflater, card.cardRows, true)
            val task = tasks[i]
            row.taskName.text = line.name
            row.taskIcon.setImageResource(IconChoice.task(task.name))
            row.taskValue.text = if (task.id in done) context.getString(R.string.task_done_pending) else line.text
            Tones.text(row.taskValue, if (task.id in done) Tone.WARNING else line.tone)
            row.root.setOnClickListener {
                actions.play(Sound.TAP)
                actions.open(Intent(context, TaskActivity::class.java).putExtra(TaskActivity.EXTRA_TASK, task.id))
            }
            Tones.gauge(row.taskGauge, line.wear, line.tone, GAUGE_DELAY_MS + i * GAUGE_STEP_MS)
            row.root.rise(i)
        }
        if (lines.isEmpty()) Rows.note(card.cardRows, R.string.follow_no_task)
        Rows.footnote(host, R.string.follow_tasks_hint)
    }

    private fun papers(host: LinearLayout, inflater: LayoutInflater, copy: PhoneCopy, actions: ScreenActions) {
        val context = host.context
        val card = card(host, inflater, R.string.follow_papers, R.drawable.ic_vm_papers)
        val today = LocalDate.now()
        val papers = SyncRead.papers(copy).sortedBy { it.remainingDays ?: Long.MAX_VALUE }
        val pending = Pending.of(ChangeQueue.open(context), ChangeKinds.PAPER, PaperChange.serializer())
            .map { it.second.paperId }.toSet()
        papers.forEachIndexed { i, paper ->
            val line = FollowView.paper(paper, today)
            val row = ItemPaperBinding.inflate(inflater, card.cardRows, true)
            row.paperName.text = line.name
            row.paperIcon.setImageResource(IconChoice.paper(paper.name))
            row.paperDetail.text = line.detail
            val waiting = paper.id in pending
            row.paperBadge.text = if (waiting) context.getString(R.string.pending_state) else line.badge
            Tones.badge(row.paperBadge, if (waiting) Tone.WARNING else line.tone)
            row.root.setOnClickListener { PaperSheet.show(context, paper, actions) }
            row.root.rise(i)
        }
        if (papers.isEmpty()) Rows.note(card.cardRows, R.string.follow_no_paper)
        Rows.footnote(host, R.string.follow_papers_hint)
    }

    private fun card(host: LinearLayout, inflater: LayoutInflater, title: Int, icon: Int): ViewListCardBinding =
        ViewListCardBinding.inflate(inflater, host, true).also {
            it.cardTitle.setText(title)
            Icons.lead(it.cardTitle, icon)
        }
}
