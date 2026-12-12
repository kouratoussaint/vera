package com.fasosoft.vera.ui

import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import com.fasosoft.vera.R
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivityThemeSettingsBinding
import com.fasosoft.vera.databinding.ItemThemeChoiceBinding
import com.fasosoft.vera.launcher.LauncherSettingsActivity
import com.fasosoft.vera.service.VeraState

/**
 * Écran « Accueil et apparence » : une carte par thème, chacune avec un aperçu à ses propres
 * couleurs, et depuis la v0.58 l'accès aux raccourcis de l'accueil (le seul endroit où choisir le thème).
 * Toucher une carte enregistre le thème et redessine l'écran ; les autres écrans suivent à leur retour.
 */
class ThemeSettingsActivity : VeraActivity() {
    private lateinit var binding: ActivityThemeSettingsBinding
    private lateinit var preferences: VeraPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityThemeSettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        preferences = VeraPreferences(this)
        binding.dock.bind(this, DockView.Destination.SETTINGS)

        val current = preferences.theme
        // v0.51 : huit thèmes, quatre par ligne
        binding.choices.orientation = LinearLayout.VERTICAL
        val gap = resources.getDimensionPixelSize(R.dimen.card_gap)
        VeraTheme.entries.chunked(THEMES_PER_ROW).forEachIndexed { rowIndex, themes ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            binding.choices.addView(
                row,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                )
                    .apply { if (rowIndex > 0) topMargin = gap },
            )
            themes.forEachIndexed { index, theme ->
                val card = ItemThemeChoiceBinding.inflate(layoutInflater, row, false)
                (card.root.layoutParams as LinearLayout.LayoutParams).marginStart = if (index == 0) 0 else gap
                bind(card, theme, selected = theme == current)
                row.addView(card.root)
            }
            repeat(THEMES_PER_ROW - themes.size) {
                row.addView(View(this), LinearLayout.LayoutParams(0, 0, 1f).apply { marginStart = gap })
            }
        }
        // v0.58 : raccourcis et écran d'accueil (l'ancienne tuile Écran d'accueil)
        binding.homeShortcuts.setOnClickListener {
            startActivity(Intent(this, LauncherSettingsActivity::class.java))
        }
        showDayNight()
        showTextSize()
        showWallpaper(this, binding, preferences, pickPhoto)
    }

    /** v0.31 : photo de fond choisie avec le sélecteur de fichiers, quand l'appareil en a un. */
    private val pickPhoto = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { photoChosen(this, preferences, WallpaperPhoto.importFromUri(this, it)) }
    }

    /** v0.21 : taille du texte ; l'écran se redessine aussitôt, les autres à leur ouverture. */
    private fun showTextSize() {
        val buttons = mapOf(
            TextSize.NORMAL to binding.textNormal,
            TextSize.LARGE to binding.textLarge,
            TextSize.EXTRA_LARGE to binding.textExtraLarge,
        )
        buttons.forEach { (size, button) ->
            button.isActivated = size == preferences.textSize
            button.setOnClickListener {
                if (preferences.textSize != size) {
                    preferences.textSize = size
                    recreate()
                }
            }
        }
    }

    /** F28 : thème clair en journée, sombre la nuit, ou toujours l'un des deux. */
    private fun showDayNight() {
        val buttons = mapOf(
            DayNightMode.AUTO to binding.dayNightAuto,
            DayNightMode.NIGHT to binding.dayNightNight,
            DayNightMode.DAY to binding.dayNightDay,
        )
        buttons.forEach { (mode, button) ->
            button.isActivated = mode == preferences.dayNight
            button.setOnClickListener {
                preferences.dayNight = mode
                buttons.forEach { (other, view) -> view.isActivated = other == mode }
                DayNight.refresh(this)
            }
        }
    }

    private fun bind(card: ItemThemeChoiceBinding, theme: VeraTheme, selected: Boolean) {
        val preview = theme.preview
        val density = resources.displayMetrics.density
        card.preview.background = rounded(getColor(preview.background), PREVIEW_RADIUS_DP * density)
        card.previewSurface.background = rounded(getColor(preview.surface), PREVIEW_RADIUS_DP * density)
        card.previewBar.background = rounded(getColor(preview.accent), BAR_RADIUS_DP * density)
        card.previewAccent.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(getColor(preview.accent))
        }
        card.previewSpeed.setTextColor(getColor(preview.text))
        card.previewSpeed.typeface = Typeface.create(preview.numbersFont, Typeface.NORMAL)

        val name = getString(theme.label)
        card.name.text = name
        card.description.setText(theme.description)
        card.defaultBadge.visibility = if (theme == VeraTheme.DEFAULT) View.VISIBLE else View.GONE
        card.state.setText(if (selected) R.string.theme_active else R.string.theme_choose)
        card.state.stateColor(if (selected) R.attr.veraPositive else R.attr.veraAccent)
        card.root.isActivated = selected
        card.root.contentDescription = getString(R.string.theme_choose_a11y, name)
        card.root.setOnClickListener {
            if (preferences.theme != theme) {
                VeraState.updateTheme(theme)
            }
        }
    }

    private fun rounded(color: Int, radius: Float) = GradientDrawable().apply {
        cornerRadius = radius
        setColor(color)
    }

    private companion object {
        const val PREVIEW_RADIUS_DP = 16f
        const val BAR_RADIUS_DP = 4f
        const val THEMES_PER_ROW = 4
    }
}
