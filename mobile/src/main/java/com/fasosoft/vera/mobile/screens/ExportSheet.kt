package com.fasosoft.vera.mobile.screens

import android.content.Context
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.backup.BackupWords
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.CsvExport
import com.fasosoft.vera.mobile.data.ExportKind
import com.fasosoft.vera.mobile.databinding.ItemFileBinding
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Icons
import com.fasosoft.vera.mobile.ui.Sheet
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Dev Vera Mobile, Vera Mobile 0.18 (planche MobileBilanExport) : trajets ou pleins en CSV, du mois
 * ou de tout le carnet, avec « Enregistrer sur le téléphone » et « Partager » (comme [FileSheet]).
 * Le fichier est refait à chaque choix, dans le cache partagé de l'appli.
 */
internal class ExportSheet private constructor(
    private val context: Context,
    private val actions: ScreenActions,
    private val month: LocalDate,
) {
    private val copy = CopyStore.copy(context)
    private val sheet = Sheet(context, context.getString(R.string.export_title))
    private val inflater = LayoutInflater.from(context)
    private var kind = ExportKind.TRIPS
    private var whole = false
    private lateinit var card: ItemFileBinding

    private fun open() {
        actions.play(Sound.SHEET)
        label(R.string.export_what, R.drawable.ic_vm_file_csv)
        chips(listOf(R.string.export_trips, R.string.export_fills).map(context::getString), 0) {
            kind = ExportKind.entries[it]
        }
        label(R.string.export_when, R.drawable.ic_vm_clock)
        val title = MONTH.format(month).replaceFirstChar { it.uppercase() }
        chips(listOf(title, context.getString(R.string.export_all)), 0) { whole = it == 1 }
        card = ItemFileBinding.inflate(inflater, sheet.content, true)
        val note = inflater.inflate(R.layout.item_note_text, sheet.content, false) as TextView
        note.setText(R.string.export_note)
        sheet.content.addView(note)
        build()
        sheet.show()
    }

    private fun label(text: Int, icon: Int) {
        val view = inflater.inflate(R.layout.item_sheet_label, sheet.content, false) as TextView
        view.setText(text)
        Icons.lead(view, icon)
        sheet.content.addView(view)
    }

    /** Une rangée de pastilles à choix unique ; [chosen] reçoit la place choisie, puis le fichier est refait. */
    private fun chips(names: List<String>, selected: Int, chosen: (Int) -> Unit) {
        val row = inflater.inflate(R.layout.item_chip_row, sheet.content, false) as LinearLayout
        val views = names.map { name ->
            (inflater.inflate(R.layout.item_car_chip, row, false) as TextView).also {
                it.text = name
                it.layoutParams.height = (CHIP_DP * context.resources.displayMetrics.density).toInt()
                row.addView(it)
            }
        }
        views.forEachIndexed { index, chip ->
            chip.isSelected = index == selected
            chip.setOnClickListener {
                actions.play(Sound.TAP)
                views.forEach { other -> other.isSelected = other == chip }
                chosen(index)
                build()
            }
        }
        sheet.content.addView(row)
    }

    private fun build() {
        val period = month.takeUnless { whole }
        val lines = when (kind) {
            ExportKind.TRIPS -> CsvExport.trips(SyncRead.trips(copy), period)
            ExportKind.FILLS -> CsvExport.fills(SyncRead.fills(copy), period)
        }
        val dir = File(context.cacheDir, SHARED).also { it.mkdirs() }
        val file = File(dir, CsvExport.name(kind, period))
        file.writeText(lines.joinToString("\n", postfix = "\n"))
        val rows = lines.size - 1
        val count = context.resources.getQuantityString(
            if (kind == ExportKind.TRIPS) R.plurals.export_trips_count else R.plurals.export_fills_count,
            rows,
            rows,
        )
        val detail = context.getString(R.string.export_detail, count, BackupWords.size(maxOf(file.length(), MIN_BYTES)))
        card.fileIcon.setImageResource(R.drawable.ic_vm_file_csv)
        card.fileName.text = file.name
        card.fileDetail.text = detail
        FileSheet.buttons(sheet, SavedFile(file, CSV, R.drawable.ic_vm_file_csv, detail), actions::play, actions::toast)
    }

    companion object {
        private val MONTH = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.FRENCH)
        private const val SHARED = "rapports"
        private const val CSV = "text/csv"
        private const val MIN_BYTES = 1024L
        private const val CHIP_DP = 48

        fun show(context: Context, actions: ScreenActions, month: LocalDate = LocalDate.now()) =
            ExportSheet(context, actions, month.withDayOfMonth(1)).open()
    }
}
