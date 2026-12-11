package com.fasosoft.vera.support

import android.os.Bundle
import com.fasosoft.vera.R
import com.fasosoft.vera.databinding.ActivityReadingBinding
import com.fasosoft.vera.ui.Reading
import com.fasosoft.vera.ui.VeraActivity

/**
 * Guide du conducteur (v0.46) : le même texte que le PDF d'une page (`docs/guide-conducteur.pdf`),
 * lu dans `assets/guide.txt` : `## ` ouvre une section, `- ` une ligne, le reste est un paragraphe.
 */
class GuideActivity : VeraActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityReadingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val reading = Reading(this, binding)
        reading.title(R.string.guide_title)
        val text = runCatching { assets.open(FILE).bufferedReader().use { it.readText() } }.getOrDefault("")
        text.lineSequence().map(String::trim).filter { it.isNotEmpty() && !it.startsWith("# ") }.forEach { line ->
            when {
                line.startsWith("## ") -> reading.section(line.removePrefix("## "))
                line.startsWith("- ") -> reading.paragraph("•  " + line.removePrefix("- "))
                else -> reading.paragraph(line)
            }
        }
    }

    private companion object {
        const val FILE = "guide.txt"
    }
}
