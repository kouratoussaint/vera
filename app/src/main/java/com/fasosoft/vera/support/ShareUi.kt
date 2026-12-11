package com.fasosoft.vera.support

import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.followup.TripPeriod
import com.fasosoft.vera.ui.VeraActivity
import kotlinx.coroutines.launch

/** Envoie [kind] depuis un écran et dit ce qui s'est passé (v0.30). */
fun share(activity: VeraActivity, kind: ShareKind, period: TripPeriod = TripPeriod.ALL) {
    Toast.makeText(activity, R.string.share_preparing, Toast.LENGTH_SHORT).show()
    activity.lifecycleScope.launch {
        val outcome = Sharing.send(activity, kind, period)
        Toast.makeText(activity, shareMessage(outcome), Toast.LENGTH_LONG).show()
    }
}

/** Message (écran ou voix) d'un envoi. */
fun shareMessage(outcome: ShareOutcome): Int = when (outcome) {
    ShareOutcome.BLUETOOTH -> R.string.share_bluetooth
    ShareOutcome.KEY -> R.string.share_key
    ShareOutcome.NO_PASSWORD -> R.string.backup_no_password
    ShareOutcome.NOTHING -> R.string.share_nothing
}
