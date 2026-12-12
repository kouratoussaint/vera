package com.fasosoft.vera.service

import android.content.Context
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.UpkeepNotes
import com.fasosoft.vera.core.support.WeeklyChecks
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.assistant.pro.ProSpeech
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.support.DriveBackup
import com.fasosoft.vera.support.DriveTokens
import java.time.LocalDate
import java.time.ZoneId

/**
 * Rappels d'entretien courant dits après la salutation : contrôles de la semaine (v0.56), points à
 * régler signalés aux contrôles (v0.60, à chaque salutation) et sauvegarde Google Drive qui ne part
 * plus depuis 7 jours (v0.60, une fois par jour au plus).
 */
internal fun upkeepNotes(
    context: Context,
    preferences: VeraPreferences,
    pro: ProSpeech,
    today: LocalDate,
): List<String> {
    // v0.58 : rappel des contrôles coupé dans Annonces de Vera
    val checksDue = WeeklyChecks.remindToday(preferences.checksDone, preferences.checksReminded, today)
    val checks = if (checksDue && preferences.checksReminder) {
        preferences.checksReminded = today
        pro.checksDue()
    } else {
        null
    }
    val problems = UpkeepNotes.problemsSentence(preferences.checksProblems)
    return listOfNotNull(checks, problems, driveNote(context, preferences, today))
}

private fun driveNote(context: Context, preferences: VeraPreferences, today: LocalDate): String? {
    val linked = DriveBackup.configured() && DriveTokens.connected(context)
    val last = DriveTokens.lastUpload(context)?.atZone(ZoneId.systemDefault())?.toLocalDate()
    if (!UpkeepNotes.driveDue(linked, last, preferences.driveReminded, today)) return null
    preferences.driveReminded = today
    DiagnosticLog.info(Area.SUIVI, "Sauvegarde Drive en retard rappelée")
    return UpkeepNotes.driveSentence(last, today, preferences.internetAllowed)
}
