package com.fasosoft.vera

import android.content.Context
import android.graphics.Color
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
 * Variantes de jour (v0.18) : chaque couleur de texte et d'état garde un contraste d'au moins
 * 4,5:1 sur le fond, les panneaux et les surfaces (panneaux translucides posés sur le fond).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JourContrasteTest {
    private val texts = listOf(
        R.attr.veraText,
        R.attr.veraTextSecondary,
        R.attr.veraTextMuted,
        R.attr.veraDanger,
        R.attr.veraWarning,
        R.attr.veraPositive,
    )
    private val backs = listOf(R.attr.veraBackground, R.attr.veraPanel, R.attr.veraSurface)

    @Test
    fun `day variants keep text readable`() {
        val app: Context = RuntimeEnvironment.getApplication()
        VeraTheme.entries.forEach { theme ->
            val context = ContextThemeWrapper(app, theme.dayStyle)
            val background = color(context, R.attr.veraBackground)
            backs.forEach { backAttr ->
                val back = ColorUtils.compositeColors(color(context, backAttr), background)
                texts.forEach { textAttr ->
                    val text = color(context, textAttr)
                    val ratio = ColorUtils.calculateContrast(ColorUtils.setAlphaComponent(text, OPAQUE), back)
                    val names = "${theme.name} ${context.resources.getResourceEntryName(textAttr)} " +
                        "sur ${context.resources.getResourceEntryName(backAttr)}"
                    assertTrue("$names : ${"%.2f".format(ratio)}", ratio >= MIN_RATIO)
                }
            }
        }
    }

    private fun color(context: Context, attr: Int): Int {
        val value = TypedValue()
        context.theme.resolveAttribute(attr, value, true)
        return if (value.resourceId !=
            0
        ) {
            context.getColor(value.resourceId)
        } else {
            value.data.takeIf { it != 0 } ?: Color.BLACK
        }
    }

    private companion object {
        const val MIN_RATIO = 4.5
        const val OPAQUE = 255
    }
}
