package com.fasosoft.vera

import android.content.Context
import android.util.TypedValue
import android.view.ContextThemeWrapper
import androidx.core.graphics.ColorUtils
import com.fasosoft.vera.ui.VeraTheme
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * v0.44 : le contrôle 7:1 des variantes de jour s'étend aux encres que les écrans posent sur
 * autre chose que la surface des cartes : accent clair (consommation, échéances), texte de
 * l'onglet actif, pastilles d'action et panneau de limitation de vitesse.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TousLesEcransContrasteTest {
    private val pairs = listOf(
        R.attr.veraAccentLight to R.attr.veraSurface,
        R.attr.veraAccentLight to R.attr.veraPanel,
        R.attr.veraTextSoft to R.attr.veraSurface,
        R.attr.veraOnNavActive to R.attr.veraNavActive,
        R.attr.veraOnAccent to R.attr.veraAccent,
        R.attr.veraOnLimitSign to R.attr.veraLimitSign,
    )

    @Test
    fun `chaque encre de jour atteint 7 sur 1 sur son fond`() {
        val app: Context = RuntimeEnvironment.getApplication()
        VeraTheme.entries.forEach { theme ->
            val context = ContextThemeWrapper(app, theme.dayStyle)
            val background = color(context, R.attr.veraBackground)
            pairs.forEach { (ink, back) ->
                val under = ColorUtils.compositeColors(color(context, back), background)
                val ratio = ColorUtils.calculateContrast(
                    ColorUtils.setAlphaComponent(color(context, ink), OPAQUE),
                    under,
                )
                val names = "${theme.name} ${context.resources.getResourceEntryName(ink)} " +
                    "sur ${context.resources.getResourceEntryName(back)}"
                assertTrue("$names : ${"%.2f".format(ratio)}", ratio >= MIN_RATIO)
            }
        }
    }

    private fun color(context: Context, attr: Int): Int {
        val value = TypedValue()
        context.theme.resolveAttribute(attr, value, true)
        return if (value.resourceId != 0) context.getColor(value.resourceId) else value.data
    }

    private companion object {
        const val MIN_RATIO = 7.0
        const val OPAQUE = 255
    }
}
