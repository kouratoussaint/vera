package com.fasosoft.vera.ui

import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.AttrRes
import com.fasosoft.vera.R
import com.fasosoft.vera.databinding.ActivityReadingBinding

/**
 * v0.45 : contenu d'une page à lire ([ActivityReadingBinding]) : titres de section, paragraphes
 * et lignes « titre + détail », toutes les couleurs venant du thème.
 */
internal class Reading(
    private val activity: VeraActivity,
    val binding: ActivityReadingBinding,
    destination: DockView.Destination = DockView.Destination.SETTINGS,
) {
    private val content: LinearLayout get() = binding.content

    init {
        binding.back.setOnClickListener { activity.finish() }
        binding.back.expandTouch()
        binding.dock.bind(activity, destination)
    }

    fun title(text: Int) = binding.title.setText(text)

    /** Bouton de l'en-tête, à droite. */
    fun action(text: Int, onClick: () -> Unit) {
        binding.action.setText(text)
        binding.action.visibility = View.VISIBLE
        binding.action.setOnClickListener { onClick() }
    }

    fun clear() = content.removeAllViews()

    fun section(text: String) = add(R.layout.item_reading_section, text)

    fun paragraph(text: String) = add(R.layout.item_reading_paragraph, text)

    /** v0.47 : un code à recopier, en très grand. */
    fun code(text: String) = add(R.layout.item_reading_code, text)

    /** Une ligne : titre, puis détail à la couleur d'état [color]. */
    fun row(title: String, detail: String, @AttrRes color: Int = R.attr.veraTextSecondary): View {
        val row = activity.layoutInflater.inflate(R.layout.item_reading_row, content, false)
        row.findViewById<TextView>(R.id.readingRowTitle).text = title
        row.findViewById<TextView>(R.id.readingRowDetail).apply {
            text = detail
            stateColor(color)
        }
        content.addView(row)
        return row
    }

    private fun add(layout: Int, text: String): TextView {
        val view = activity.layoutInflater.inflate(layout, content, false) as TextView
        view.text = text
        content.addView(view)
        return view
    }
}
