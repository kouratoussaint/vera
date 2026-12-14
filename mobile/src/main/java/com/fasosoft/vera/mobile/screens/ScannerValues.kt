package com.fasosoft.vera.mobile.screens

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.Tone
import com.fasosoft.vera.mobile.databinding.ActivityScannerBinding
import com.fasosoft.vera.mobile.databinding.ItemValueBinding
import com.fasosoft.vera.mobile.scanner.Pid
import com.fasosoft.vera.mobile.scanner.PidCatalog
import com.fasosoft.vera.mobile.scanner.Scanner
import com.fasosoft.vera.mobile.scanner.ScannerPrefs
import com.fasosoft.vera.mobile.scanner.ScannerStatus
import com.fasosoft.vera.mobile.scanner.ScannerWords
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Icons
import com.fasosoft.vera.mobile.ui.Tones

/**
 * Carte « Toutes les valeurs » de l'écran du boîtier (Vera Mobile 0.10) : tout ce que la voiture
 * fournit parmi les valeurs normalisées, par famille, en mots et avec l'unité ; le point rouge
 * ajoute une valeur aux enregistrements. Hors liaison, la liste de la dernière voiture lue reste.
 */
internal class ScannerValues(
    private val context: Context,
    private val b: ActivityScannerBinding,
    private val play: (Sound) -> Unit,
    private val toast: (String) -> Unit,
) {
    private val prefs = ScannerPrefs(context)
    private var recorded = prefs.recorded
    private var expanded = false
    private var built: List<Pid>? = null
    private val rows = mutableMapOf<Int, ItemValueBinding>()

    init {
        Scanner.recorded = recorded
        b.allToggle.setOnClickListener {
            play(Sound.TAP)
            expanded = !expanded
            show(Scanner.status)
        }
    }

    fun show(status: ScannerStatus) {
        if (status.supported.isNotEmpty() && status.supported != prefs.supported) prefs.supported = status.supported
        val pids = PidCatalog.readable(status.supported.ifEmpty { prefs.supported })
        b.allSummary.text = summary(pids, status.connected)
        b.allToggle.visibility = if (pids.isEmpty()) View.GONE else View.VISIBLE
        b.allToggle.setText(if (expanded) R.string.scanner_all_hide else R.string.scanner_all_show)
        b.allList.visibility = if (expanded && pids.isNotEmpty()) View.VISIBLE else View.GONE
        Scanner.browsing = expanded && pids.isNotEmpty()
        if (!expanded) return
        if (pids != built) build(pids)
        rows.forEach { (code, row) -> row.valueValue.text = text(PidCatalog.of(code), status.values[code]) }
    }

    /** « 34 valeurs fournies par la voiture · 2 en plus dans les enregistrements ». */
    private fun summary(pids: List<Pid>, connected: Boolean): String {
        val count = context.resources.getQuantityString(R.plurals.scanner_all_count, pids.size, pids.size)
        val extra = pids.count { it.code in recorded }
        return when {
            pids.isEmpty() -> context.getString(R.string.scanner_all_unknown)
            !connected -> "$count. ${context.getString(R.string.scanner_all_last_car)}"
            extra > 0 -> "$count · ${context.getString(R.string.scanner_all_recorded, extra)}"
            else -> count
        }
    }

    private fun build(pids: List<Pid>) {
        built = pids
        rows.clear()
        b.allList.removeAllViews()
        val inflater = LayoutInflater.from(context)
        pids.groupBy { it.group }.toSortedMap().forEach { (group, list) ->
            val title = inflater.inflate(R.layout.item_group_title, b.allList, false) as TextView
            title.text = group.title
            Icons.lead(title, IconChoice.group(group), ICON_DP, R.color.vm_accent)
            b.allList.addView(title)
            list.forEach { pid ->
                val row = ItemValueBinding.inflate(inflater, b.allList, true)
                row.valueName.text = pid.name
                row.valueRecord.setOnClickListener { toggle(pid, row) }
                mark(pid, row)
                rows[pid.code] = row
            }
        }
    }

    private fun toggle(pid: Pid, row: ItemValueBinding) {
        play(Sound.TAP)
        recorded = if (pid.code in recorded) recorded - pid.code else recorded + pid.code
        prefs.recorded = recorded
        Scanner.recorded = recorded
        mark(pid, row)
        if (Scanner.recording != null) toast(context.getString(R.string.scanner_all_next))
        show(Scanner.status)
    }

    private fun mark(pid: Pid, row: ItemValueBinding) {
        val on = pid.code in recorded
        val tone = if (on) Tone.DANGER else Tone.NEUTRAL
        row.valueRecord.setColorFilter(ContextCompat.getColor(context, Tones.color(tone)))
        row.valueRecord.alpha = if (on) 1f else OFF_ALPHA
        val label = if (on) R.string.scanner_all_unrecord else R.string.scanner_all_record
        row.valueRecord.contentDescription = context.getString(label, pid.name)
    }

    /** « 1 234 tr/min », « 0,998 λ », « 8,0° », « 12 min », « 255 ou plus » ; « — » tant que rien n'est lu. */
    private fun text(pid: Pid?, value: Double?): String = when {
        pid == null || value == null -> "—"
        pid.unit == "s" -> ScannerWords.duration((value * MS).toLong())
        pid.unit == "°" -> "${pid.format(value)}°"
        pid.saturated(value) -> "${pid.format(value)} ${pid.unit} ou plus".replace("  ", " ")
        else -> "${pid.format(value)} ${pid.unit}".trim()
    }

    private companion object {
        const val OFF_ALPHA = 0.35f
        const val MS = 1_000
        const val ICON_DP = 18
    }
}
