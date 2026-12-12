package com.fasosoft.vera.support

import android.content.Context
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.UpkeepNotes
import java.time.LocalDate
import java.time.ZoneId

/**
 * État de Google Drive en quelques mots (« Drive : pas relié », « Drive : il y a 3 jours »), pour la
 * tuile Sauvegarde (v0.58, v0.60) et le bouton de l'écran Sauvegarde (v0.64.1).
 */
fun driveStatus(context: Context): String {
    val last = DriveTokens.lastUpload(context)?.atZone(ZoneId.systemDefault())?.toLocalDate()
    return when {
        !DriveBackup.configured() -> context.getString(R.string.drive_short_off)
        !DriveTokens.connected(context) -> context.getString(R.string.drive_short_not_linked)
        last == null -> context.getString(R.string.drive_short_never)
        else -> context.getString(
            R.string.drive_short_on,
            UpkeepNotes.ago(UpkeepNotes.daysSince(last, LocalDate.now()) ?: 0),
        )
    }
}

/** Texte du bouton Google Drive de l'écran Sauvegarde : « Drive : pas relié · Relier ». */
fun driveButton(context: Context): String {
    val linked = DriveBackup.configured() && DriveTokens.connected(context)
    val action = context.getString(if (linked) R.string.drive_button_open else R.string.drive_button_link)
    return "${driveStatus(context)} · $action"
}
