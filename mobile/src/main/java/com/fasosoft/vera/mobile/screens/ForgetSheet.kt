package com.fasosoft.vera.mobile.screens

import android.content.Context
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Sheet

/**
 * Dev Vera Mobile, Vera Mobile 0.18 (planche MobileAideConfidentialite) : fenêtres de l'appli à la
 * place de celles d'Android. « Oublier cette Vera ? » (ce qui est effacé, ce qui reste, bouton rouge)
 * et « Licences ».
 */
internal object ForgetSheet {
    /** [confirm] est appelé après « Oublier cette Vera » ; « Annuler » ou la croix ferment. */
    fun show(context: Context, play: (Sound) -> Unit, confirm: () -> Unit) {
        play(Sound.SHEET)
        val sheet = Sheet(context, context.getString(R.string.forget_title))
        val inflater = LayoutInflater.from(context)
        text(sheet, inflater, R.string.forget_lead).apply {
            setTextColor(context.getColor(R.color.vm_text))
            textSize = LEAD_SP
        }
        val card = inflater.inflate(R.layout.item_info_card, sheet.content, false) as LinearLayout
        card.addView(
            (inflater.inflate(R.layout.item_note_text, card, false) as TextView).apply {
                setText(R.string.forget_erased)
                setPadding(0, 0, 0, 0)
            },
        )
        context.getString(R.string.forget_erased_items).split('|').forEach { line ->
            val item = inflater.inflate(R.layout.item_note_text, card, false) as TextView
            item.text = "• $line"
            item.setTextColor(context.getColor(R.color.vm_text))
            card.addView(item)
        }
        sheet.content.addView(card)
        text(sheet, inflater, R.string.forget_kept)
        sheet.save.idle(R.drawable.ic_vm_trash, R.string.action_forget) {
            sheet.dismiss()
            confirm()
        }
        sheet.save.danger()
        sheet.secondary(context.getString(R.string.cancel)) {
            play(Sound.TAP)
            sheet.dismiss()
        }
        sheet.show()
    }

    fun licences(context: Context, play: (Sound) -> Unit) {
        play(Sound.SHEET)
        val sheet = Sheet(context, context.getString(R.string.settings_licences))
        text(sheet, LayoutInflater.from(context), R.string.licences_text)
        sheet.noSave()
        sheet.show()
    }

    private fun text(sheet: Sheet, inflater: LayoutInflater, text: Int): TextView =
        (inflater.inflate(R.layout.item_note_text, sheet.content, false) as TextView).also {
            it.setText(text)
            sheet.content.addView(it)
        }

    private const val LEAD_SP = 15f
}
