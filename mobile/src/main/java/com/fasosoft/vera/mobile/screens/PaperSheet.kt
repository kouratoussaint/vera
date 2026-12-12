package com.fasosoft.vera.mobile.screens

import android.content.Context
import android.view.LayoutInflater
import com.fasosoft.vera.core.sync.ChangeKinds
import com.fasosoft.vera.core.sync.PaperChange
import com.fasosoft.vera.core.sync.PaperData
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.changes.Changes
import com.fasosoft.vera.mobile.data.Words
import com.fasosoft.vera.mobile.databinding.ViewNoteBinding
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.DateField
import com.fasosoft.vera.mobile.ui.Sheet
import java.time.LocalDate

/** Échéance d'un papier (onglet Papiers du suivi, lot M2) : nouvelle date, ou plus d'échéance. */
internal object PaperSheet {
    private const val CLOSE_MS = 700L

    fun show(context: Context, paper: PaperData, actions: ScreenActions) {
        actions.play(Sound.SHEET)
        val sheet = Sheet(context, context.getString(R.string.paper_title, paper.name))
        val start = Words.date(paper.dueDate) ?: LocalDate.now().plusYears(1)
        val date = DateField(sheet.content, R.string.paper_due, start, latest = null)
        ViewNoteBinding.inflate(LayoutInflater.from(context), sheet.content, true).noteText.setText(R.string.task_note)
        val label = context.getString(R.string.label_paper, paper.name)
        sheet.save.idle(R.drawable.ic_vm_done_bold, R.string.task_save) {
            val refused = Changes.submit(
                context,
                ChangeKinds.PAPER,
                PaperChange(paper.id, date.date?.toString()),
                PaperChange.serializer(),
                label,
            )
            done(sheet, actions, refused, context)
        }
        if (paper.dueDate != null) {
            sheet.secondary(context.getString(R.string.paper_clear)) {
                date.clear()
                val refused = Changes.submit(
                    context,
                    ChangeKinds.PAPER,
                    PaperChange(paper.id, null),
                    PaperChange.serializer(),
                    label,
                )
                done(sheet, actions, refused, context)
            }
        }
        sheet.show()
    }

    private fun done(sheet: Sheet, actions: ScreenActions, refused: String?, context: Context) {
        if (refused != null) {
            actions.play(Sound.ERROR)
            return
        }
        sheet.save.done(R.string.saved)
        actions.play(Sound.SUCCESS)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            sheet.dismiss()
            actions.toast(context.getString(R.string.toast_paper_sent))
            actions.refresh()
        }, CLOSE_MS)
    }
}
