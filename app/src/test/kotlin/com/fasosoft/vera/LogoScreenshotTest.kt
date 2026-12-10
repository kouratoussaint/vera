package com.fasosoft.vera

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Logo D « Poignées » (v0.24) : icône de l'appli (carrée et ronde), version une couleur et icône
 * de notification à sa vraie taille et agrandie.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-mdpi")
class LogoScreenshotTest {
    private lateinit var activity: ComponentActivity

    @Test
    fun icones() {
        activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.WHITE)
            setPadding(PAD, PAD, PAD, PAD)
        }
        row.addView(cell("Icône", activity.getDrawable(R.mipmap.ic_launcher), ICON, Color.WHITE))
        row.addView(cell("Ronde", activity.getDrawable(R.mipmap.ic_launcher_round), ICON, Color.WHITE))
        row.addView(
            cell("Une couleur", activity.getDrawable(R.drawable.ic_launcher_monochrome), ICON, LIGHT, NIGHT),
        )
        row.addView(
            cell("Notification 24", activity.getDrawable(R.drawable.ic_stat_vera), STAT, NIGHT, Color.WHITE),
        )
        row.addView(
            cell("Notification ×4", activity.getDrawable(R.drawable.ic_stat_vera), ICON, NIGHT, Color.WHITE),
        )
        activity.setContentView(row)
        row.measure(
            View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY),
        )
        row.layout(0, 0, WIDTH, HEIGHT)
        row.captureRoboImage("logo_icones.png")
    }

    private fun cell(
        label: String,
        drawable: android.graphics.drawable.Drawable?,
        size: Int,
        background: Int,
        tint: Int? = null,
    ): View = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(PAD, 0, PAD, 0)
        addView(
            ImageView(activity).apply {
                setImageDrawable(drawable)
                setBackgroundColor(background)
                tint?.let { imageTintList = ColorStateList.valueOf(it) }
                scaleType = ImageView.ScaleType.FIT_CENTER
            },
            LinearLayout.LayoutParams(BOX, BOX).apply { gravity = Gravity.CENTER_HORIZONTAL },
        )
        (getChildAt(0) as ImageView).setPadding((BOX - size) / 2, (BOX - size) / 2, (BOX - size) / 2, (BOX - size) / 2)
        addView(
            TextView(activity).apply {
                text = label
                textSize = LABEL_SP
                setTextColor(NIGHT)
                gravity = Gravity.CENTER
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
    }

    private companion object {
        const val WIDTH = 900
        const val HEIGHT = 240
        const val PAD = 16
        const val BOX = 128
        const val ICON = 112
        const val STAT = 24
        const val LABEL_SP = 14f
        val NIGHT = Color.rgb(0x0E, 0x11, 0x16)
        val LIGHT = Color.rgb(0xF2, 0xF4, 0xF7)
    }
}
