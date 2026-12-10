package com.fasosoft.vera

import android.content.Context
import android.graphics.Color
import android.util.TypedValue
import android.view.ContextThemeWrapper
import androidx.core.graphics.ColorUtils
import com.fasosoft.vera.ui.VeraTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * P1 « Clair renforcé » (v0.25) : dans les 3 thèmes de jour, chaque couleur de texte et d'état
 * atteint au moins 7:1 sur la surface des cartes, le blanc des pastilles aussi sur chaque couleur
 * d'action ou d'état ; cartes et panneaux opaques, sans halo.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PleinSoleilContrasteTest {
    private val inks = listOf(
        R.attr.veraText,
        R.attr.veraTextSecondary,
        R.attr.veraTextSoft,
        R.attr.veraTextMuted,
        R.attr.veraAccent,
        R.attr.veraAccent2,
        R.attr.veraPositive,
        R.attr.veraPositiveStrong,
        R.attr.veraWarning,
        R.attr.veraDanger,
    )
    private val fills = listOf(R.attr.veraAccent, R.attr.veraPositive, R.attr.veraWarning, R.attr.veraDanger)

    private val app: Context = RuntimeEnvironment.getApplication()

    @Test
    fun `chaque texte et chaque etat atteint 7 sur 1 sur la surface`() = forEachDay { name, context ->
        val surface = color(context, R.attr.veraSurface)
        inks.forEach { ink ->
            val ratio = ColorUtils.calculateContrast(color(context, ink), surface)
            assertTrue("$name ${entry(ink)} : ${"%.2f".format(ratio)}", ratio >= MIN_RATIO)
        }
    }

    @Test
    fun `le blanc des pastilles atteint 7 sur 1`() = forEachDay { name, context ->
        fills.forEach { fill ->
            val ratio = ColorUtils.calculateContrast(Color.WHITE, color(context, fill))
            assertTrue("$name blanc sur ${entry(fill)} : ${"%.2f".format(ratio)}", ratio >= MIN_RATIO)
        }
        assertEquals("$name veraOnAccent", Color.WHITE, color(context, R.attr.veraOnAccent))
    }

    @Test
    fun `cartes opaques sans halo ni teinte`() = forEachDay { name, context ->
        assertEquals("$name veraPanel opaque", OPAQUE, Color.alpha(color(context, R.attr.veraPanel)))
        assertEquals("$name veraPanel = surface", color(context, R.attr.veraSurface), color(context, R.attr.veraPanel))
        // « Toutes les applis » d'Harmattan reste un bouton plein (veraShortcutAllTint) : ce n'est pas une teinte
        listOf(R.attr.veraGlow1, R.attr.veraGlow2, R.attr.veraShortcutTint1, R.attr.veraShortcutTint4).forEach {
            assertEquals("$name ${entry(it)} transparent", 0, Color.alpha(color(context, it)))
        }
        assertTrue(
            "$name veraPleinSoleil",
            context.theme.obtainStyledAttributes(intArrayOf(R.attr.veraPleinSoleil)).let { a ->
                a.getBoolean(0, false).also { a.recycle() }
            },
        )
    }

    private fun forEachDay(check: (String, Context) -> Unit) = VeraTheme.entries.forEach { theme ->
        check(theme.name, ContextThemeWrapper(app, theme.dayStyle))
    }

    private fun entry(attr: Int) = app.resources.getResourceEntryName(attr)

    private fun color(context: Context, attr: Int): Int {
        val value = TypedValue()
        check(context.theme.resolveAttribute(attr, value, true)) { "Attribut absent : ${entry(attr)}" }
        return if (value.resourceId != 0) context.getColor(value.resourceId) else value.data
    }

    private companion object {
        const val MIN_RATIO = 7.0
        const val OPAQUE = 255
    }
}
