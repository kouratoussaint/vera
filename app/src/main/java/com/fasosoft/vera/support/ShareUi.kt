package com.fasosoft.vera.support

import android.app.AlertDialog
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.followup.TripPeriod
import com.fasosoft.vera.ui.VeraActivity
import kotlinx.coroutines.launch

/** Envoie [kind] depuis un écran et dit ce qui s'est passé (v0.30) ; v0.48 : au [format] donné. */
fun share(
    activity: VeraActivity,
    kind: ShareKind,
    period: TripPeriod = TripPeriod.ALL,
    format: ShareFormat = kind.formats.first(),
) {
    Toast.makeText(activity, R.string.share_preparing, Toast.LENGTH_SHORT).show()
    activity.lifecycleScope.launch {
        val outcome = Sharing.send(activity, kind, period, format)
        Toast.makeText(activity, shareMessage(outcome), Toast.LENGTH_LONG).show()
    }
}

/** v0.48 : fait choisir le format (PDF d'abord) quand il y en a plusieurs, puis envoie. */
fun chooseAndShare(activity: VeraActivity, kind: ShareKind, period: TripPeriod = TripPeriod.ALL) {
    if (kind.formats.size == 1) {
        share(activity, kind, period)
        return
    }
    val labels = kind.formats.map { activity.getString(formatLabel(it)) }.toTypedArray()
    AlertDialog.Builder(activity)
        .setTitle(R.string.share_format_title)
        .setItems(labels) { _, which -> share(activity, kind, period, kind.formats[which]) }
        .setNegativeButton(android.R.string.cancel, null)
        .show()
}

private fun formatLabel(format: ShareFormat): Int = when (format) {
    ShareFormat.PDF -> R.string.share_format_pdf
    ShareFormat.CSV -> R.string.share_format_csv
    ShareFormat.TEXT -> R.string.share_format_text
    ShareFormat.BACKUP -> R.string.share_format_backup
}

/** Message (écran ou voix) d'un envoi. */
fun shareMessage(outcome: ShareOutcome): Int = when (outcome) {
    ShareOutcome.BLUETOOTH -> R.string.share_bluetooth
    ShareOutcome.KEY -> R.string.share_key
    ShareOutcome.NO_PASSWORD -> R.string.backup_no_password
    ShareOutcome.NOTHING -> R.string.share_nothing
}
