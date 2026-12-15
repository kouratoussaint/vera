package com.fasosoft.vera.mobile.screens

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.fasosoft.vera.mobile.EngineActivity
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.ScannerActivity
import com.fasosoft.vera.mobile.report.Sharing
import com.fasosoft.vera.mobile.sound.Sound

/**
 * Dev Vera Mobile, Vera Mobile 0.14 (planche MobileReglagesRanges) : les quatre outils, ouverts
 * de la même façon depuis Réglages › Outils et depuis la rangée « Outils » de l'accueil.
 */
internal object ToolActions {
    fun scanner(context: Context, actions: ScreenActions) {
        actions.play(Sound.TAP)
        context.startActivity(Intent(context, ScannerActivity::class.java))
    }

    fun engine(context: Context, actions: ScreenActions) {
        actions.play(Sound.TAP)
        context.startActivity(Intent(context, EngineActivity::class.java))
    }

    /** Fait le PDF sur un fil, puis ouvre sa fenêtre (Enregistrer sur le téléphone, Partager). */
    fun report(context: Context, actions: ScreenActions) {
        actions.play(Sound.TAP)
        actions.toast(context.getString(R.string.report_making))
        val main = Handler(Looper.getMainLooper())
        Thread {
            val file = runCatching { Sharing.report(context) }.getOrNull()
            main.post {
                if (file != null) ReportSheet.show(context, file, actions) else actions.play(Sound.ERROR)
            }
        }.start()
    }

    fun backup(context: Context, actions: ScreenActions) = BackupSheet.show(context, actions)
}
