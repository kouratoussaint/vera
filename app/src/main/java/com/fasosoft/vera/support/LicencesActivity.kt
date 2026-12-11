package com.fasosoft.vera.support

import android.os.Bundle
import com.fasosoft.vera.R
import com.fasosoft.vera.databinding.ActivityReadingBinding
import com.fasosoft.vera.ui.Reading
import com.fasosoft.vera.ui.VeraActivity

/**
 * Licences (v0.45) : Vera, ses composants et ses polices, avec les textes complets, lus dans
 * `assets/licences.txt` (rassemblé par `scripts/licences/generer_licences.py`).
 */
class LicencesActivity : VeraActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityReadingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val reading = Reading(this, binding)
        reading.title(R.string.licences_title)
        val text = runCatching { assets.open(FILE).bufferedReader().use { it.readText() } }
            .getOrDefault(getString(R.string.licences_missing))
        // Un paragraphe par bloc : un seul TextView de 35 ko serait lent à défiler sur l'autoradio
        text.split(BLOCK).map(String::trim).filter(String::isNotEmpty).forEach(reading::paragraph)
    }

    private companion object {
        const val FILE = "licences.txt"
        val BLOCK = Regex("\n\\s*\n")
    }
}
