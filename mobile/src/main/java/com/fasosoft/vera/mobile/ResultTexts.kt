package com.fasosoft.vera.mobile

import android.content.Context
import com.fasosoft.vera.core.sync.LinkAttempt
import com.fasosoft.vera.core.sync.SyncMessage
import java.util.Locale

/** Textes des résultats d'essai : une liaison, ou la liste des tentatives. */
internal object ResultTexts {
    private const val MS_PER_S = 1000.0

    fun once(context: Context, attempt: LinkAttempt, welcome: SyncMessage.Welcome?): String =
        if (attempt.ok && welcome != null) {
            context.getString(
                R.string.once_ok,
                String.format(Locale.FRANCE, "%.1f", attempt.connectMs / MS_PER_S),
                attempt.channel,
                attempt.roundTripMs ?: 0,
                attempt.kilobytesPerSecond ?: 0,
                welcome.veraVersion,
                if (welcome.moving) context.getString(R.string.once_moving) else "",
            )
        } else {
            context.getString(R.string.once_failed, attempt.failure)
        }

    fun attempts(context: Context, done: List<LinkAttempt>): String = done.mapIndexed { index, attempt ->
        if (attempt.ok) {
            context.getString(
                R.string.attempt_ok,
                index + 1,
                attempt.connectMs,
                attempt.channel,
                attempt.roundTripMs ?: 0,
                attempt.kilobytesPerSecond ?: 0,
            )
        } else {
            context.getString(R.string.attempt_failed, index + 1, attempt.failure)
        }
    }.joinToString("\n")
}
