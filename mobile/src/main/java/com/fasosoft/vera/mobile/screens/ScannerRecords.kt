package com.fasosoft.vera.mobile.screens

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.backup.BackupWords
import com.fasosoft.vera.mobile.data.Ages
import com.fasosoft.vera.mobile.data.Tone
import com.fasosoft.vera.mobile.data.Words
import com.fasosoft.vera.mobile.databinding.ActivityScannerBinding
import com.fasosoft.vera.mobile.databinding.ItemLineBinding
import com.fasosoft.vera.mobile.scanner.Recording
import com.fasosoft.vera.mobile.scanner.RecordingStore
import com.fasosoft.vera.mobile.scanner.Scanner
import com.fasosoft.vera.mobile.scanner.ScannerStatus
import com.fasosoft.vera.mobile.scanner.ScannerWords
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Icons
import com.fasosoft.vera.mobile.ui.Sheet
import com.fasosoft.vera.mobile.ui.Tones

/**
 * Carte « Enregistrements » de l'écran du boîtier (Vera Mobile 0.9) : commencer ou arrêter, durée
 * et nombre de relevés en cours, liste des fichiers gardés ; un fichier s'enregistre sur le téléphone,
 * se partage (CSV) ou se supprime depuis sa fenêtre (0.12).
 */
internal class ScannerRecords(
    private val context: Context,
    private val b: ActivityScannerBinding,
    private val play: (Sound) -> Unit,
    private val toast: (String) -> Unit,
) {
    private var wasRecording = false

    init {
        b.record.setOnClickListener {
            play(Sound.TAP)
            Scanner.record(context, Scanner.recording == null)
        }
    }

    fun show(status: ScannerStatus) {
        val run = Scanner.recording
        val recording = run != null
        b.record.isEnabled = recording || status.connected
        b.record.alpha = if (b.record.isEnabled) 1f else DIMMED
        b.record.setText(if (recording) R.string.scanner_record_stop else R.string.scanner_record)
        val icon = ContextCompat.getDrawable(context, if (recording) R.drawable.ic_vm_stop else R.drawable.ic_vm_rec)
        icon?.setTint(ContextCompat.getColor(context, Tones.color(Tone.DANGER)))
        b.record.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null)
        b.recordState.text = when {
            run != null -> context.getString(
                R.string.scanner_record_running,
                ScannerWords.duration(System.currentTimeMillis() - run.startAt),
                "${Words.thousands(run.points)} relevé${if (run.points > 1) "s" else ""}",
            )
            status.autoStopAt != null -> context.getString(
                R.string.scanner_record_auto_stopped,
                Ages.clock(status.autoStopAt),
            )
            status.connected -> context.getString(R.string.scanner_record_ready)
            else -> context.getString(R.string.scanner_record_idle)
        }
        if (wasRecording != recording) refresh()
        wasRecording = recording
    }

    /** Les fichiers gardés, du plus récent au plus ancien (sauf celui qui s'écrit). */
    fun refresh() {
        val list = b.recordList
        list.removeAllViews()
        val writing = Scanner.recording?.file
        val records = RecordingStore.list(context).filter { it.file != writing }
        if (records.isEmpty()) Rows.note(list, R.string.scanner_record_none)
        records.forEach { record -> row(record) }
    }

    private fun row(record: Recording) {
        val row = ItemLineBinding.inflate(LayoutInflater.from(context), b.recordList, true)
        row.lineIcon.setImageResource(R.drawable.ic_vm_file_csv)
        row.lineIcon.setColorFilter(ContextCompat.getColor(context, Tones.color(Tone.ACCENT)))
        row.lineTitle.text = record.summary.startAt?.let { Ages.moment(it) } ?: record.file.name
        row.lineDetail.text = ScannerWords.summary(record.summary)
        row.lineDetail.visibility = View.VISIBLE
        row.root.isClickable = true
        row.root.setBackgroundResource(android.R.drawable.list_selector_background)
        row.root.setOnClickListener { open(record) }
    }

    private fun open(record: Recording) {
        play(Sound.SHEET)
        val sheet = Sheet(context, context.getString(R.string.scanner_record_title))
        val s = record.summary
        val saved = SavedFile(
            record.file,
            "text/csv",
            R.drawable.ic_vm_file_csv,
            context.getString(
                R.string.scanner_record_file_detail,
                Words.thousands(s.points),
                BackupWords.size(record.file.length()),
            ),
        )
        FileSheet.card(sheet, saved)
        s.startAt?.let { FileSheet.info(sheet, context.getString(R.string.scanner_info_start), Ages.moment(it)) }
        FileSheet.info(sheet, context.getString(R.string.scanner_info_duration), ScannerWords.duration(s.durationMs))
        FileSheet.info(sheet, context.getString(R.string.scanner_info_distance), "${Words.decimal(s.distanceKm)} km")
        s.l100?.let {
            FileSheet.info(sheet, context.getString(R.string.scanner_info_l100), "${Words.decimal(it)} L/100")
        }
        s.maxSpeedKmh?.let { FileSheet.info(sheet, context.getString(R.string.scanner_info_max), "$it km/h") }
        delete(sheet, record)
        FileSheet.buttons(sheet, saved, play, toast)
        sheet.show()
    }

    /** « Supprimer » : discret, en rouge, sous les informations. */
    private fun delete(sheet: Sheet, record: Recording) {
        val link = TextView(context)
        link.setText(R.string.scanner_record_delete)
        link.setTextColor(ContextCompat.getColor(context, R.color.vm_danger_text))
        link.textSize = DELETE_SP
        link.minHeight = (MIN_TOUCH_DP * context.resources.displayMetrics.density).toInt()
        link.gravity = Gravity.CENTER_VERTICAL
        link.setBackgroundResource(android.R.drawable.list_selector_background)
        Icons.lead(link, R.drawable.ic_vm_close, ICON_DP, R.color.vm_danger_text)
        link.setOnClickListener {
            RecordingStore.delete(record.file)
            sheet.dismiss()
            play(Sound.TAP)
            toast(context.getString(R.string.scanner_record_deleted))
            refresh()
        }
        sheet.content.addView(link)
    }

    private companion object {
        const val DIMMED = 0.5f
        const val DELETE_SP = 15f
        const val MIN_TOUCH_DP = 48
        const val ICON_DP = 18
    }
}
