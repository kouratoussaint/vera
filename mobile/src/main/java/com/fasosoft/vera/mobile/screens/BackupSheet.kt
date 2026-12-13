package com.fasosoft.vera.mobile.screens

import android.content.Context
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.backup.BackupStore
import com.fasosoft.vera.mobile.backup.BackupWords
import com.fasosoft.vera.mobile.data.Ages
import com.fasosoft.vera.mobile.databinding.ViewNoteBinding
import com.fasosoft.vera.mobile.report.Sharing
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Sheet

/**
 * La copie de la sauvegarde de Vera (lot M3, protocole 5) : sa date et sa taille ; « Rendre à Vera »
 * l'envoie à l'autoradio, qui la propose ensuite en notification (Vera ne restaure jamais seule) ;
 * « Partager le fichier » pour la garder ailleurs. Le fichier reste chiffré par le mot de passe de Vera.
 */
internal object BackupSheet {
    private const val TEXT_SP = 15f
    private const val LINE = 1.3f

    fun show(context: Context, actions: ScreenActions) {
        actions.play(Sound.SHEET)
        val sheet = Sheet(context, context.getString(R.string.backup_title))
        val saved = BackupStore.latest(context)
        val text = TextView(context)
        text.textSize = TEXT_SP
        text.setTextColor(ContextCompat.getColor(context, R.color.vm_text_soft))
        text.setLineSpacing(0f, LINE)
        text.text = when {
            saved != null -> context.getString(
                R.string.backup_detail,
                Ages.moment(saved.createdAt),
                BackupWords.size(saved.size),
            )
            else -> BackupWords.missing(BackupStore.reason(context))
        }
        sheet.content.addView(text)
        ViewNoteBinding.inflate(
            android.view.LayoutInflater.from(context),
            sheet.content,
            true,
        ).noteText.setText(R.string.backup_note)
        if (saved == null) {
            sheet.save.idle(R.drawable.ic_vm_sync, R.string.backup_copy_now) {
                actions.play(Sound.TAP)
                sheet.dismiss()
                actions.link.check(asked = true)
            }
        } else {
            sheet.save.idle(R.drawable.ic_vm_sync, R.string.backup_restore) { restore(context, sheet, actions) }
            sheet.secondary(context.getString(R.string.backup_share)) {
                Sharing.share(context, saved.file, "application/octet-stream")
            }
        }
        sheet.show()
    }

    private fun restore(context: Context, sheet: Sheet, actions: ScreenActions) {
        actions.play(Sound.TAP)
        sheet.save.busy(R.string.backup_sending)
        actions.link.restore { problem, stored ->
            when {
                stored?.ok == true -> {
                    sheet.save.done(R.string.backup_received)
                    actions.play(Sound.SUCCESS)
                    actions.toast(context.getString(R.string.toast_backup_sent))
                }
                else -> {
                    sheet.save.idle(R.drawable.ic_vm_sync, R.string.backup_restore) { restore(context, sheet, actions) }
                    actions.play(Sound.ERROR)
                    actions.toast(problem?.let { context.getString(it.text) } ?: BackupWords.refused(stored?.reason))
                }
            }
        }
    }
}
