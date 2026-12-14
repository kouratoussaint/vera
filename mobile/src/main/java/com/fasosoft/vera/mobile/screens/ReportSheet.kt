package com.fasosoft.vera.mobile.screens

import android.content.Context
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.backup.BackupWords
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Formats
import com.fasosoft.vera.mobile.ui.Sheet
import java.io.File

/**
 * Dev Vera Mobile, Vera Mobile 0.12 (planche MobileEnregistrer) : le rapport pour le garagiste, une
 * fois fait. Véhicule, kilométrage et codes défaut, puis « Enregistrer sur le téléphone » ou « Partager ».
 */
internal object ReportSheet {
    fun show(context: Context, file: File, actions: ScreenActions) {
        actions.play(Sound.SHEET)
        val sheet = Sheet(context, context.getString(R.string.settings_report))
        val saved = SavedFile(
            file,
            "application/pdf",
            R.drawable.ic_vm_file_pdf,
            context.getString(R.string.report_file_detail, BackupWords.size(file.length())),
        )
        FileSheet.card(sheet, saved)
        val copy = CopyStore.copy(context)
        val vehicle = SyncRead.vehicle(copy)
        vehicle?.name?.takeIf { it.isNotBlank() }?.let {
            FileSheet.info(sheet, context.getString(R.string.report_info_vehicle), it)
        }
        vehicle?.odometerKm?.let {
            FileSheet.info(
                sheet,
                context.getString(R.string.report_info_odometer),
                "${Formats.thousands(it.toLong())} km",
            )
        }
        val engine = SyncRead.engine(copy)
        val codes = when {
            engine?.codes == null -> context.getString(R.string.home_codes_unread)
            engine.codes.orEmpty().isEmpty() -> context.getString(R.string.home_codes_none)
            else -> context.getString(R.string.home_codes_count, engine.codes.orEmpty().size)
        }
        FileSheet.info(sheet, context.getString(R.string.home_codes), codes)
        FileSheet.buttons(sheet, saved, actions::play, actions::toast)
        sheet.show()
    }
}
