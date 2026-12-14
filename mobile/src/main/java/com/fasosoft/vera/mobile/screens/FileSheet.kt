package com.fasosoft.vera.mobile.screens

import android.view.LayoutInflater
import androidx.annotation.DrawableRes
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.databinding.ItemFileBinding
import com.fasosoft.vera.mobile.databinding.ItemInfoBinding
import com.fasosoft.vera.mobile.report.PhoneSave
import com.fasosoft.vera.mobile.report.Sharing
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Sheet
import java.io.File

/** Un fichier de l'appli qu'on peut garder : le fichier, son type MIME, son icône, sa description. */
internal class SavedFile(val file: File, val type: String, @DrawableRes val icon: Int, val detail: String)

/**
 * Dev Vera Mobile, Vera Mobile 0.12 (planche MobileEnregistrer) : la fenêtre d'un fichier qui se
 * partage (rapport PDF, copie de la sauvegarde, enregistrement CSV). Carte du fichier, ses
 * informations, puis « Enregistrer sur le téléphone » et « Partager » côte à côte.
 */
internal object FileSheet {
    /** La carte du fichier, en haut du contenu. */
    fun card(sheet: Sheet, saved: SavedFile) {
        val card = ItemFileBinding.inflate(LayoutInflater.from(sheet.content.context), sheet.content, true)
        card.fileIcon.setImageResource(saved.icon)
        card.fileName.text = saved.file.name
        card.fileDetail.text = saved.detail
    }

    fun info(sheet: Sheet, label: String, value: String) {
        val row = ItemInfoBinding.inflate(LayoutInflater.from(sheet.content.context), sheet.content, true)
        row.infoLabel.text = label
        row.infoValue.text = value
    }

    /** Les deux boutons : le grand enregistre sur le téléphone, celui au trait partage. */
    fun buttons(sheet: Sheet, saved: SavedFile, play: (Sound) -> Unit, toast: (String) -> Unit) {
        val context = sheet.content.context
        sheet.save.idle(R.drawable.ic_vm_save_phone, R.string.save_on_phone) {
            play(Sound.TAP)
            sheet.dismiss()
            PhoneSave.save(context, saved.file, saved.type) { ok ->
                play(if (ok) Sound.SUCCESS else Sound.ERROR)
                toast(context.getString(if (ok) R.string.save_done else R.string.save_failed))
            }
        }
        sheet.secondary(context.getString(R.string.share_title), R.drawable.ic_vm_share_nodes) {
            play(Sound.TAP)
            Sharing.share(context, saved.file, saved.type)
        }
    }
}
