package com.fasosoft.vera.mobile.screens

import android.content.Context
import android.view.LayoutInflater
import android.widget.LinearLayout
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.fasosoft.vera.core.sync.PhoneCopy
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.databinding.ItemToolBinding
import com.fasosoft.vera.mobile.scanner.Scanner
import com.fasosoft.vera.mobile.scanner.ScannerPrefs

/**
 * Dev Vera Mobile, Vera Mobile 0.14 (planche MobileReglagesRanges) : la rangée « Outils » de
 * l'accueil, Boîtier · Moteur · Rapport · Sauvegarde (idée du porteur, 15 déc.), chacun avec un mot
 * sous son nom : liaison du boîtier, température du liquide, « PDF », date de la dernière copie.
 */
internal object HomeTools {
    private class Tool(@DrawableRes val icon: Int, @StringRes val name: Int, val detail: String, val open: () -> Unit)

    fun fill(row: LinearLayout, copy: PhoneCopy, actions: ScreenActions) {
        val context = row.context
        row.removeAllViews()
        val gap = (GAP_DP * context.resources.displayMetrics.density).toInt()
        tools(context, copy, actions).forEachIndexed { i, tool ->
            val b = ItemToolBinding.inflate(LayoutInflater.from(context), row, false)
            b.toolIcon.setImageResource(tool.icon)
            b.toolName.setText(tool.name)
            b.toolDetail.text = tool.detail
            b.root.contentDescription = "${context.getString(tool.name)}, ${tool.detail}"
            b.root.setOnClickListener { tool.open() }
            val params = b.root.layoutParams as LinearLayout.LayoutParams
            if (i > 0) params.marginStart = gap
            row.addView(b.root, params)
        }
    }

    private fun tools(context: Context, copy: PhoneCopy, actions: ScreenActions): List<Tool> {
        val coolant = SyncRead.engine(copy)?.coolantC?.let { "$it °C" } ?: "—"
        return listOf(
            Tool(R.drawable.ic_vm_box_wifi, R.string.tools_scanner, scanner(context)) {
                ToolActions.scanner(context, actions)
            },
            Tool(R.drawable.ic_vm_engine_block, R.string.tools_engine, coolant) {
                ToolActions.engine(context, actions)
            },
            Tool(R.drawable.ic_vm_file_pdf, R.string.tools_report, context.getString(R.string.tools_report_detail)) {
                ToolActions.report(context, actions)
            },
            Tool(R.drawable.ic_vm_file_backup, R.string.tools_backup, PracticalRows.backupDate(context)) {
                ToolActions.backup(context, actions)
            },
        )
    }

    /** « relié », sinon la liaison choisie : « Wi-Fi » ou « Bluetooth ». */
    private fun scanner(context: Context): String = when {
        Scanner.status.connected -> context.getString(R.string.tools_scanner_on)
        ScannerPrefs(context).target.wifi -> context.getString(R.string.tools_scanner_wifi)
        else -> context.getString(R.string.tools_scanner_bt)
    }

    private const val GAP_DP = 8
}
