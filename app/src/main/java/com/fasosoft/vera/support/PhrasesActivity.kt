package com.fasosoft.vera.support

import android.os.Bundle
import android.view.View
import com.fasosoft.vera.R
import com.fasosoft.vera.core.nlu.IntentMatcher
import com.fasosoft.vera.core.nlu.PhraseGuide
import com.fasosoft.vera.databinding.ActivityReadingBinding
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.Reading
import com.fasosoft.vera.ui.VeraActivity

/**
 * « Que dire à Vera » (v0.61) : une phrase d'exemple par formulation connue, rangée par sujet et
 * tirée du catalogue des intentions ([PhraseGuide]) : la page suit toujours ce que Vera comprend.
 */
class PhrasesActivity : VeraActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityReadingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val reading = Reading(this, binding, DockView.Destination.TALK)
        reading.title(R.string.phrases_title)
        reading.paragraph(getString(R.string.phrases_intro))
        PhraseGuide.sections(IntentMatcher.loadFrench().catalog).forEach { section ->
            reading.section(section.title)
            section.phrases.forEach { phrase ->
                reading.row("« $phrase »", "").findViewById<View>(R.id.readingRowDetail).visibility = View.GONE
            }
        }
    }
}
