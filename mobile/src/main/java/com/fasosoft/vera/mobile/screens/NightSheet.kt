package com.fasosoft.vera.mobile.screens

import android.content.Context
import android.view.LayoutInflater
import android.widget.TextView
import com.fasosoft.vera.mobile.AppPrefs
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.databinding.ViewNoteBinding
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.NightMode
import com.fasosoft.vera.mobile.ui.Sheet

/**
 * Réglages › Cette appli › Mode nuit (Vera Mobile 0.8) : automatique, toujours nuit ou toujours
 * jour. Enregistré, l'appli se redessine aussitôt dans le nouveau mode. Ne touche pas au thème de Vera.
 */
internal object NightSheet {
    fun show(context: Context, actions: ScreenActions) {
        actions.play(Sound.SHEET)
        val prefs = AppPrefs(context)
        val sheet = Sheet(context, context.getString(R.string.settings_night))
        var chosen = prefs.night
        val rows = NightMode.CHOICES.map { choice ->
            val row = LayoutInflater.from(context).inflate(R.layout.item_choice, sheet.content, false) as TextView
            row.setText(NightMode.label(choice))
            row.isSelected = choice == chosen
            sheet.content.addView(row)
            choice to row
        }
        rows.forEach { (choice, row) ->
            row.setOnClickListener {
                actions.play(Sound.TAP)
                chosen = choice
                rows.forEach { (other, view) -> view.isSelected = other == choice }
            }
        }
        val note = ViewNoteBinding.inflate(LayoutInflater.from(context), sheet.content, true)
        note.noteText.setText(R.string.night_note)
        note.noteIcon.setImageResource(R.drawable.ic_vm_theme)
        sheet.save.idle(R.drawable.ic_vm_done_bold, R.string.task_save) {
            sheet.dismiss()
            if (chosen != prefs.night) {
                prefs.night = chosen
                actions.restyle()
            }
        }
        sheet.show()
    }
}
