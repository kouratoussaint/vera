package com.fasosoft.vera.ui

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import com.fasosoft.vera.databinding.ActivitySettingsBinding
import com.fasosoft.vera.databinding.ItemSettingsEntryBinding

/**
 * Une ligne : un écran à ouvrir, ou un réglage oui / non quand [toggle] n'est pas nul ; [action]
 * remplace « Ouvrir » (« Changer » pour un choix qui tourne).
 */
internal class SettingsEntry(
    val title: Int,
    val value: String,
    val toggle: Boolean? = null,
    val action: Int? = null,
    val onClick: () -> Unit,
)

/** Deux colonnes de lignes, chacune sous son titre ; la seconde peut manquer. */
internal class SettingsColumns(
    val leftTitle: Int,
    val left: List<SettingsEntry>,
    val rightTitle: Int? = null,
    val right: List<SettingsEntry> = emptyList(),
)

/**
 * Un groupe de réglages (v0.58, ADR 0036), ouvert par sa tuile des Réglages : Conduite, Annonces
 * de Vera, Diagnostic, Internet et mises à jour, À propos. Remplace l'ancien écran « Avancé ».
 */
abstract class SettingsGroupActivity : VeraActivity() {
    private lateinit var binding: ActivitySettingsBinding

    /** Titre de l'écran. */
    protected abstract val titleRes: Int

    internal abstract fun columns(): SettingsColumns

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.title.setText(titleRes)
        binding.dock.bind(this, DockView.Destination.SETTINGS)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    /** Redessine les lignes (après un interrupteur). */
    protected fun render() {
        val columns = columns()
        binding.leftTitle.setText(columns.leftTitle)
        fill(binding.left, columns.left)
        binding.rightColumn.visibility = if (columns.rightTitle == null) View.GONE else View.VISIBLE
        columns.rightTitle?.let(binding.rightTitle::setText)
        fill(binding.right, columns.right)
    }

    private fun fill(column: LinearLayout, entries: List<SettingsEntry>) {
        column.removeAllViews()
        entries.forEach { entry ->
            val row = ItemSettingsEntryBinding.inflate(layoutInflater, column, false)
            row.title.setText(entry.title)
            row.value.text = entry.value
            row.root.contentDescription = "${getString(entry.title)}, ${entry.value}"
            row.root.setOnClickListener { entry.onClick() }
            // Un réglage oui / non montre un interrupteur ; un écran, « Ouvrir »
            row.open.visibility = if (entry.toggle == null) View.VISIBLE else View.GONE
            entry.action?.let(row.open::setText)
            row.toggle.visibility = if (entry.toggle == null) View.GONE else View.VISIBLE
            entry.toggle?.let { on ->
                row.toggle.isChecked = on
                row.toggle.onChange = { entry.onClick() }
            }
            Motion.pressable(row.root)
            column.addView(row.root)
        }
    }
}
