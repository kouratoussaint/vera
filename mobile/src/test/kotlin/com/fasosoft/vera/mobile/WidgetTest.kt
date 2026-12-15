package com.fasosoft.vera.mobile

import android.appwidget.AppWidgetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.WidgetFacts
import com.fasosoft.vera.mobile.widget.SmallWidget
import com.fasosoft.vera.mobile.widget.WideWidget
import com.fasosoft.vera.mobile.widget.Widgets
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Dev Vera Mobile, Vera Mobile 0.20 : widgets de l'écran d'accueil (planche MobileWidgetReservoir). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-port-night-xhdpi")
class WidgetTest {
    private val app = RuntimeEnvironment.getApplication()

    @Before
    fun prepare() {
        CopyStore.use(Essais.copie(), System.currentTimeMillis(), app)
    }

    @Test
    fun `ce que montrent les widgets`() {
        val facts = WidgetFacts.of(Essais.copie())!!
        assertEquals("Corolla", facts.short)
        assertEquals("Toyota Corolla 2014", facts.long)
        assertEquals(148_320, facts.km)
        assertEquals(62, facts.fuel)
        assertEquals("Assurance", facts.due?.name)
        assertTrue(facts.per100 != null)
        assertNull(WidgetFacts.of(com.fasosoft.vera.core.sync.PhoneCopy()))
        val day = LocalDate.of(2026, 12, 15)
        val at = day.atTime(10, 40).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals("données de 10:40", Widgets.age(app, at, day))
        assertEquals("données du 15 déc.", Widgets.age(app, at, day.plusDays(2)))
    }

    @Test
    fun `widgets dessines depuis la copie, et vides sans Vera`() {
        val manager = shadowOf(AppWidgetManager.getInstance(app))
        val small = manager.createWidget(SmallWidget::class.java, R.layout.widget_small)
        val wide = manager.createWidget(WideWidget::class.java, R.layout.widget_wide)
        Widgets.refresh(app)
        val smallView = manager.getViewFor(small)
        assertEquals("148\u202f320", smallView.findViewById<TextView>(R.id.widgetKm).text.toString())
        assertTrue(smallView.findViewById<TextView>(R.id.widgetDue).text.startsWith("Assurance dans"))
        val wideView = manager.getViewFor(wide)
        assertEquals("62 %", wideView.findViewById<TextView>(R.id.widgetFuel).text.toString())
        snap(smallView, 150, 150, "mobile_widget_petit_nuit.png")
        snap(wideView, 330, 150, "mobile_widget_large_nuit.png")
        val empty = Widgets.views(app, null, wide = false).apply(app, FrameLayout(app))
        assertEquals("Associe Vera dans l’appli", empty.findViewById<TextView>(R.id.widgetDue).text.toString())
    }

    private fun snap(view: View, widthDp: Int, heightDp: Int, name: String) {
        val density = app.resources.displayMetrics.density
        val frame = FrameLayout(app)
        (view.parent as? ViewGroup)?.removeView(view)
        frame.addView(view, FrameLayout.LayoutParams((widthDp * density).toInt(), (heightDp * density).toInt()))
        frame.measure(
            View.MeasureSpec.makeMeasureSpec((widthDp * density).toInt(), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec((heightDp * density).toInt(), View.MeasureSpec.EXACTLY),
        )
        frame.layout(0, 0, frame.measuredWidth, frame.measuredHeight)
        val bitmap = Bitmap.createBitmap(frame.measuredWidth, frame.measuredHeight, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(BACKGROUND)
        frame.draw(Canvas(bitmap))
        val file = File("../app/build/outputs/roborazzi/$name").absoluteFile.also { it.parentFile?.mkdirs() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, QUALITY, it) }
    }

    private companion object {
        const val BACKGROUND = 0xFF2A2F4A.toInt()
        const val QUALITY = 100
    }
}
