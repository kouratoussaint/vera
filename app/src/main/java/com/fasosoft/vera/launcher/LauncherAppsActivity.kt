package com.fasosoft.vera.launcher

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.fasosoft.vera.R
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.launcher.AppCatalog
import com.fasosoft.vera.feature.launcher.AppEntry
import com.fasosoft.vera.feature.launcher.AppFilter
import com.fasosoft.vera.feature.launcher.AppGroup
import com.fasosoft.vera.feature.launcher.ShortcutTarget
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.expandTouch
import com.fasosoft.vera.ui.panel
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.ui.themeFont
import com.fasosoft.vera.ui.views.Glow
import com.fasosoft.vera.ui.views.GlowDrawable

/**
 * Toutes les applis (maquette LanceurApplis) : filtres, recherche, grille de six colonnes.
 * Un appui ouvre l'appli ; un appui long la met en raccourci de l'accueil.
 */
class LauncherAppsActivity : VeraActivity() {
    private lateinit var targets: LauncherTargets
    private lateinit var store: LauncherStore
    private lateinit var picker: ShortcutPicker
    private var filter = AppFilter.ALL
    private var query = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_launcher_apps)
        // Maquette LanceurApplis : un seul halo cyan, en haut au centre (Aurore)
        val glow = themeColor(R.attr.veraGlow1)
        if (Color.alpha(glow) > 0) {
            findViewById<View>(R.id.appsRoot).background = GlowDrawable(
                themeColor(R.attr.veraBackground),
                listOf(Glow(GLOW_X, GLOW_Y, dp(GLOW_RX), dp(GLOW_RY), glow)),
            )
        }
        store = LauncherStore(this)
        targets = LauncherTargets(this, InstalledApps(this))
        picker = ShortcutPicker(this, targets, store, LauncherActivity.styleOf(VeraPreferences(this).theme))
        findViewById<View>(R.id.back).apply {
            setOnClickListener { finish() }
            expandTouch()
        }
        findViewById<View>(R.id.appsVoice).setOnClickListener { ListeningActivity.open(this) }
        findViewById<View>(R.id.appsCustomize).setOnClickListener {
            startActivity(Intent(this, LauncherSettingsActivity::class.java))
        }
        findViewById<EditText>(R.id.appsSearch).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit

            override fun afterTextChanged(s: Editable?) {
                query = s?.toString().orEmpty()
                grid()
            }
        })
        filters()
    }

    override fun onResume() {
        super.onResume()
        // Liste relue à chaque retour : une appli a pu être installée ou retirée
        targets.reload()
        grid()
    }

    private fun filters() {
        val container = findViewById<LinearLayout>(R.id.appsFilters)
        container.removeAllViews()
        FILTERS.forEachIndexed { index, (value, label) ->
            val on = value == filter
            container.addView(
                TextView(this).apply {
                    text = getString(label)
                    textSize = FILTER_SP
                    typeface = themeFont(R.attr.veraFontMedium)
                    gravity = android.view.Gravity.CENTER
                    setPadding(dp(FILTER_PADDING).toInt(), 0, dp(FILTER_PADDING).toInt(), 0)
                    setTextColor(themeColor(if (on) R.attr.veraOnAccent else R.attr.veraTextSoft))
                    background = getDrawable(if (on) R.drawable.bg_l_filter_on else R.drawable.bg_l_filter)
                    setOnClickListener {
                        filter = value
                        filters()
                        grid()
                    }
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.MATCH_PARENT,
                )
                    .apply { if (index > 0) marginStart = dp(FILTER_GAP).toInt() },
            )
        }
    }

    private fun grid() {
        val config = store.config
        val kept = config.shortcuts(LauncherActivity.styleOf(VeraPreferences(this).theme))
            .mapNotNull { (it as? ShortcutTarget.App)?.key }.toSet() +
            targets.apps.filter { it.packageName == packageName }.map { it.key }
        val hidden = if (config.hideUnused) {
            store.usage.hidden(
                targets.apps,
                kept,
                System.currentTimeMillis(),
            )
        } else {
            emptySet()
        }
        val apps = AppCatalog.filter(targets.apps, filter, packageName, query, hidden)
        val grid = findViewById<LinearLayout>(R.id.appsGrid)
        grid.removeAllViews()
        apps.chunked(COLUMNS).forEachIndexed { row, chunk -> grid.addView(row(chunk, row > 0)) }
        findViewById<View>(R.id.appsEmpty).visibility = if (apps.isEmpty()) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.appsHint).text = if (hidden.isEmpty()) {
            getString(R.string.launcher_apps_hint)
        } else {
            resources.getQuantityString(R.plurals.launcher_apps_hidden, hidden.size, hidden.size)
        }
    }

    private fun row(apps: List<AppEntry>, spaced: Boolean): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val inflater = LayoutInflater.from(this)
        repeat(COLUMNS) { column ->
            val app = apps.getOrNull(column)
            val cell = inflater.inflate(R.layout.item_launcher_app, row, false)
            if (column > 0) (cell.layoutParams as LinearLayout.LayoutParams).marginStart = dp(GAP).toInt()
            if (app == null) cell.visibility = View.INVISIBLE else cell(cell, app)
            row.addView(cell)
        }
        row.layoutParams =
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { if (spaced) topMargin = dp(GAP).toInt() }
        return row
    }

    private fun cell(cell: View, app: AppEntry) {
        val (icon, tint) = when (AppCatalog.groupOf(app, packageName)) {
            AppGroup.DRIVING -> R.attr.veraAppIcon1 to R.attr.veraAppTint1
            AppGroup.MEDIA -> R.attr.veraAppIcon2 to R.attr.veraAppTint2
            AppGroup.TOOLS -> R.attr.veraAppIcon3 to R.attr.veraAppTint3
        }
        cell.findViewById<View>(R.id.appTile).background = panel(themeColor(tint), dp(TILE_RADIUS))
        cell.findViewById<ImageView>(R.id.appIcon).apply {
            val mockup = AppIcons.of(app, packageName)
            if (mockup != null) {
                setImageResource(mockup)
                imageTintList = ColorStateList.valueOf(themeColor(icon))
            } else {
                setImageDrawable(targets.icon(app))
                imageTintList = null
            }
        }
        cell.findViewById<TextView>(R.id.appLabel).text = app.label
        cell.contentDescription = app.label
        cell.setOnClickListener { targets.open(this, app) }
        cell.setOnLongClickListener {
            picker.pin(app) {}
            true
        }
    }

    private companion object {
        const val COLUMNS = 6
        const val GLOW_X = 0.5f
        const val GLOW_Y = 0f
        const val GLOW_RX = 700f
        const val GLOW_RY = 400f
        const val GAP = 14f
        const val TILE_RADIUS = 20f
        const val FILTER_SP = 16f
        const val FILTER_PADDING = 22f
        const val FILTER_GAP = 10f
        val FILTERS = listOf(
            AppFilter.ALL to R.string.launcher_filter_all,
            AppFilter.DRIVING to R.string.launcher_filter_driving,
            AppFilter.MEDIA to R.string.launcher_filter_media,
            AppFilter.CAR to R.string.launcher_filter_car,
            AppFilter.TOOLS to R.string.launcher_filter_tools,
        )
    }
}
