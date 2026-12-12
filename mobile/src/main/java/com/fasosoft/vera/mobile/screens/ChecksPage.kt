package com.fasosoft.vera.mobile.screens

import android.view.LayoutInflater
import android.widget.LinearLayout
import com.fasosoft.vera.core.sync.PhoneCopy
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.Tone
import com.fasosoft.vera.mobile.data.Words
import com.fasosoft.vera.mobile.databinding.ViewChecksBinding
import com.fasosoft.vera.mobile.databinding.ViewListCardBinding
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.ui.Tones

/**
 * Onglet Contrôles du suivi (maquette MobileSuiviOnglets) : les contrôles de la semaine, faits ou à
 * faire, et les points à régler notés dans Vera. Cocher depuis le téléphone arrive au lot M2.
 */
internal object ChecksPage {
    private const val FULL = 100

    fun show(host: LinearLayout, inflater: LayoutInflater, copy: PhoneCopy) {
        val context = host.context
        val checks = SyncRead.checks(copy)
        val b = ViewChecksBinding.inflate(inflater, host, true)
        val done = checks != null && !checks.due
        b.checksRing.show(if (done) FULL else 0, Tones.color(if (done) Tone.POSITIVE else Tone.ACCENT))
        b.checksIcon.setImageResource(if (done) R.drawable.ic_vm_done else R.drawable.ic_vm_pending)
        b.checksIcon.setColorFilter(context.getColor(Tones.color(if (done) Tone.POSITIVE else Tone.ACCENT)))
        val last = Words.date(checks?.lastDone)
        b.checksState.text = when {
            done && last != null -> context.getString(R.string.checks_done, Words.dayMonth(last))
            last == null -> context.getString(R.string.checks_never)
            else -> context.getString(R.string.checks_due)
        }
        b.root.rise(0)
        val card = ViewListCardBinding.inflate(inflater, host, true)
        card.cardTitle.setText(R.string.checks_problems)
        val problems = checks?.problems.orEmpty()
        problems.forEach { Rows.line(card.cardRows, inflater, Line(R.drawable.ic_vm_alert, Tone.WARNING, it)) }
        if (problems.isEmpty()) Rows.note(card.cardRows, R.string.checks_no_problem)
        card.root.rise(1)
        Rows.footnote(host, R.string.follow_read_only)
    }
}
