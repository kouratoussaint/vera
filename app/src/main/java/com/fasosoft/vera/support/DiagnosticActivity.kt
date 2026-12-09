package com.fasosoft.vera.support

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.text.inSpans
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.DiagnosticEntry
import com.fasosoft.vera.core.support.DiagnosticFormat
import com.fasosoft.vera.core.support.DiagnosticReport
import com.fasosoft.vera.core.support.Level
import com.fasosoft.vera.databinding.ActivityDiagnosticBinding
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.listening.VoiceKeys
import com.fasosoft.vera.ui.NavRail
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.themeColor
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Journal de diagnostic (F32) : état de l'appareil, dernières lignes du journal, et export du
 * rapport nettoyé sur une clé USB ou une carte SD, pour le joindre à un ticket GitHub.
 */
class DiagnosticActivity : VeraActivity() {
    private lateinit var binding: ActivityDiagnosticBinding

    private val saveReport = registerForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        uri?.let(::writeReport)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDiagnosticBinding.inflate(layoutInflater)
        setContentView(binding.root)
        NavRail.bind(this, binding.rail, NavRail.Destination.SETTINGS)
        binding.info.text = DiagnosticInfo.collect(this).joinToString("\n") { (key, value) -> "$key : $value" }
        binding.save.setOnClickListener { save() }
        binding.share.setOnClickListener { share() }
        binding.clear.setOnClickListener {
            DiagnosticLog.clear()
            Toast.makeText(this, R.string.diagnostic_cleared, Toast.LENGTH_SHORT).show()
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { DiagnosticLog.entries.collect(::render) }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (VoiceKeys.isVoiceKey(keyCode)) {
            ListeningActivity.open(this)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun render(entries: List<DiagnosticEntry>) {
        val recent = entries.takeLast(SHOWN).asReversed()
        if (recent.isEmpty()) {
            binding.log.setText(R.string.diagnostic_empty)
            return
        }
        val text = SpannableStringBuilder()
        recent.forEach { entry ->
            val color = when (entry.level) {
                Level.ERROR -> themeColor(R.attr.veraDanger)
                Level.WARN -> themeColor(R.attr.veraWarning)
                Level.INFO -> themeColor(R.attr.veraText)
            }
            text.inSpans(ForegroundColorSpan(color)) { append(DiagnosticFormat.format(entry).take(LINE_MAX)) }
            text.append('\n')
        }
        binding.log.text = text
    }

    private fun report(): String =
        DiagnosticReport.build(DiagnosticInfo.collect(this), DiagnosticLog.entries.value, DiagnosticInfo.secrets(this))

    private fun fileName() = "vera-diagnostic-${LocalDate.now()}.md"

    /** Fenêtre « Enregistrer sous » d'Android ; à défaut, dossier de Vera sur le stockage de l'appareil. */
    private fun save() {
        try {
            saveReport.launch(fileName())
        } catch (_: ActivityNotFoundException) {
            val folder = getExternalFilesDir(null) ?: filesDir
            val file = File(folder, fileName())
            lifecycleScope.launch {
                val written = withContext(Dispatchers.IO) { runCatching { file.writeText(report()) }.isSuccess }
                val message = if (written) {
                    getString(
                        R.string.diagnostic_saved_at,
                        file.path,
                    )
                } else {
                    getString(R.string.diagnostic_save_failed)
                }
                Toast.makeText(this@DiagnosticActivity, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun writeReport(uri: Uri) {
        lifecycleScope.launch {
            val written = withContext(Dispatchers.IO) {
                try {
                    contentResolver.openOutputStream(uri)?.use { it.write(report().toByteArray()) } != null
                } catch (_: IOException) {
                    false
                }
            }
            val message = if (written) R.string.diagnostic_saved else R.string.diagnostic_save_failed
            Toast.makeText(this@DiagnosticActivity, message, Toast.LENGTH_LONG).show()
        }
    }

    private fun share() {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report())
        try {
            startActivity(Intent.createChooser(send, getString(R.string.diagnostic_share)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.diagnostic_no_share, Toast.LENGTH_LONG).show()
        }
    }

    private companion object {
        const val SHOWN = 120
        const val LINE_MAX = 400
    }
}
