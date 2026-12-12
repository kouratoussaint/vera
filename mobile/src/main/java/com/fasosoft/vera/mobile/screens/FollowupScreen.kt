package com.fasosoft.vera.mobile.screens

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import com.fasosoft.vera.core.sync.PhoneCopy
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.FollowView
import com.fasosoft.vera.mobile.databinding.ItemPaperBinding
import com.fasosoft.vera.mobile.databinding.ItemTaskBinding
import com.fasosoft.vera.mobile.databinding.ScreenFollowupBinding
import com.fasosoft.vera.mobile.databinding.ViewListCardBinding
import com.fasosoft.vera.mobile.motion.Easing
import com.fasosoft.vera.mobile.motion.enterScreen
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Tab
import com.fasosoft.vera.mobile.ui.Tones
import java.time.LocalDate

/**
 * Suivi (maquettes MobileSuivi et MobileSuiviOnglets) : trois onglets, Entretiens (jauges
 * d'usure), Papiers (pastilles d'échéance), Contrôles de la semaine ([ChecksPage]). En lecture
 * seule : la saisie arrive au lot M2.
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
            page(b, inflater, direction)
        }
        page(b, inflater, direction = 0)
        return b.root
    }

    private fun page(b: ScreenFollowupBinding, inflater: LayoutInflater, direction: Int) {
        val copy = CopyStore.copy(b.root.context)
        b.followContent.removeAllViews()
        when (chosen) {
            0 -> tasks(b.followContent, inflater, copy)
            1 -> papers(b.followContent, inflater, copy)
            else -> ChecksPage.show(b.followContent, inflater, copy)
        }
        if (direction != 0) b.followContent.enterScreen(direction)
    }

    private fun tasks(host: LinearLayout, inflater: LayoutInflater, copy: PhoneCopy) {
        val card = card(host, inflater, R.string.follow_tasks)
        val lines = FollowView.tasks(SyncRead.tasks(copy))
        lines.forEachIndexed { i, line ->
            val row = ItemTaskBinding.inflate(inflater, card.cardRows, true)
            row.taskName.text = line.name
            row.taskValue.text = line.text
            Tones.text(row.taskValue, line.tone)
            Tones.gauge(row.taskGauge, line.wear, line.tone, GAUGE_DELAY_MS + i * GAUGE_STEP_MS)
            row.root.rise(i)
        }
        if (lines.isEmpty()) Rows.note(card.cardRows, R.string.follow_no_task)
        Rows.footnote(host, R.string.follow_read_only)
    }

    private fun papers(host: LinearLayout, inflater: LayoutInflater, copy: PhoneCopy) {
        val card = card(host, inflater, R.string.follow_papers)
        val today = LocalDate.now()
        val papers = SyncRead.papers(copy).sortedBy { it.remainingDays ?: Long.MAX_VALUE }
        papers.forEachIndexed { i, paper ->
            val line = FollowView.paper(paper, today)
            val row = ItemPaperBinding.inflate(inflater, card.cardRows, true)
            row.paperName.text = line.name
            row.paperDetail.text = line.detail
            row.paperBadge.text = line.badge
            Tones.badge(row.paperBadge, line.tone)
            row.root.rise(i)
        }
        if (papers.isEmpty()) Rows.note(card.cardRows, R.string.follow_no_paper)
        Rows.footnote(host, R.string.follow_read_only)
    }

    private fun card(host: LinearLayout, inflater: LayoutInflater, title: Int): ViewListCardBinding =
        ViewListCardBinding.inflate(inflater, host, true).also { it.cardTitle.setText(title) }
}
