package com.fasosoft.vera.mobile

import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import com.fasosoft.vera.core.sync.ChangeCheck
import com.fasosoft.vera.core.sync.ChangeKinds
import com.fasosoft.vera.core.sync.SettingChange
import com.fasosoft.vera.core.sync.SettingKeys
import com.fasosoft.vera.core.sync.VehicleData
import com.fasosoft.vera.mobile.car.CarColor
import com.fasosoft.vera.mobile.car.CarLook
import com.fasosoft.vera.mobile.car.CarPrefs
import com.fasosoft.vera.mobile.car.CarShape
import com.fasosoft.vera.mobile.car.VeraCar
import com.fasosoft.vera.mobile.changes.ChangeQueue
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.VeraVersion
import com.fasosoft.vera.mobile.screens.CarSheet
import com.fasosoft.vera.mobile.ui.Tab
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import java.time.Duration
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/**
 * Dev Vera Mobile, Vera Mobile 0.16 : la voiture gardée par Vera 0.78 (planche MobileVoitureVera) :
 * ordre des choix, changements envoyés comme réglages, Vera plus ancienne.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-port-night-xhdpi")
class VoitureVeraTest {
    private val app = RuntimeEnvironment.getApplication()
    private val corolla = VehicleData(
        1,
        "Toyota Corolla 2014 · 11 GH 4521",
        "Awa",
        make = "Toyota",
        model = "Corolla LE",
        year = 2014,
    )

    @Before
    fun calme() {
        AppPrefs(app).motion = false
        Essais.associer(app)
        reset()
        CopyStore.use(Essais.copie(Essais.vera().copy(vehicle = corolla)), System.currentTimeMillis(), app)
    }

    @After
    fun reset() {
        val prefs = CarPrefs(app)
        prefs.shape = null
        prefs.color = CarColor.BLANC
        ChangeQueue.clear(app)
        VeraVersion.clear(app)
    }

    @Test
    fun `Vera, puis le telephone, puis le modele, puis la berline`() {
        val hilux = VeraCar.of(corolla.copy(model = "Hilux", color = "GRIS"), emptyMap())
        val look = CarLook.of("Ma voiture", null, CarColor.BLANC, hilux)
        assertEquals(CarShape.PICKUP, look.shape)
        assertEquals(CarColor.GRIS, look.color)
        assertFalse(look.chosen)
        assertEquals(CarShape.SUV, CarLook.of(null, CarShape.SUV, CarColor.BLANC, hilux).shape)
        val body = hilux.copy(body = CarShape.BREAK)
        assertEquals(CarShape.BREAK, CarLook.of(null, CarShape.SUV, CarColor.BLANC, body).shape)
        assertEquals(CarShape.BERLINE, CarLook.of("Voiture d’Awa", null, CarColor.ROUGE, VeraCar()).shape)
        assertEquals(CarColor.ROUGE, CarLook.of(null, null, CarColor.ROUGE, VeraCar()).color)
        assertEquals("Toyota Corolla LE · 2014", VeraCar.of(corolla, emptyMap()).full)

        val asked = mapOf(SettingKeys.VEHICLE_COLOR to JsonPrimitive("ROUGE"), SettingKeys.VEHICLE_MODEL to JsonNull)
        val pending = VeraCar.of(corolla, asked)
        assertEquals(CarColor.ROUGE, pending.color)
        assertNull(pending.model)
        assertEquals("Toyota", pending.make)
        assertTrue(pending.pending)
        assertFalse(VeraCar.of(corolla, emptyMap()).pending)
    }

    @Test
    fun `seules les valeurs changees partent, et la version de Vera decide`() {
        val from = VeraCar.of(corolla, emptyMap())
        val to = from.copy(year = null, body = CarShape.BERLINE, color = CarColor.BLANC)
        val changes = to.changesFrom(from).toMap()
        assertEquals(setOf(SettingKeys.VEHICLE_YEAR, SettingKeys.VEHICLE_BODY, SettingKeys.VEHICLE_COLOR), changes.keys)
        assertEquals(JsonNull, changes[SettingKeys.VEHICLE_YEAR])
        assertEquals(JsonPrimitive("BERLINE"), changes[SettingKeys.VEHICLE_BODY])
        assertTrue(from.changesFrom(from).isEmpty())

        assertTrue(VeraVersion.atLeast("0.79.0", "0.78"))
        assertTrue(VeraVersion.atLeast("0.78", "0.78"))
        assertFalse(VeraVersion.atLeast("0.77.2", "0.78"))
        assertFalse(VeraVersion.atLeast("illisible", "0.78"))
        assertTrue(VeraVersion.keepsCar(app))
        VeraVersion.keep(app, "0.77.0")
        assertFalse(VeraVersion.keepsCar(app))
        Forget.all(app)
        assertNull(VeraVersion.of(app))
    }

    /** Vera 0.79 : le modèle tapé part dans la file, la ligne et l'accueil passent en ambre. */
    @Test
    fun `Ma voiture envoie le modele a Vera`() {
        VeraVersion.keep(app, "0.79.0")
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        CarSheet.show(activity, activity)
        idle()
        capture("mobile_ma_voiture_vera_nuit.png")
        val dialog = ShadowDialog.getLatestDialog()
        val row = dialog.findViewById<LinearLayout>(R.id.carModelRow)
        row.getChildAt(1).findViewById<EditText>(R.id.fieldInput).setText("Corolla XLi")
        dialog.findViewById<View>(R.id.carColors).let { (it as LinearLayout).getChildAt(5) }
            .let { (it as LinearLayout).getChildAt(0).performClick() }
        dialog.findViewById<View>(R.id.sheetSave).performClick()
        idle()

        val sent = ChangeQueue.open(app).filter { it.change.kind == ChangeKinds.SETTING }
            .map { ChangeCheck.read(it.change, SettingChange.serializer()) }.associate { it.key to it.value }
        assertEquals(JsonPrimitive("Corolla XLi"), sent[SettingKeys.VEHICLE_MODEL])
        assertEquals(JsonPrimitive("ROUGE"), sent[SettingKeys.VEHICLE_COLOR])
        assertFalse(SettingKeys.VEHICLE_BODY in sent)
        assertFalse(SettingKeys.VEHICLE_MAKE in sent)
        assertEquals(CarColor.ROUGE, CarPrefs(app).color)

        activity.refresh()
        idle()
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.carPending).visibility)
        capture("mobile_voiture_attente_nuit.png")
        activity.go(Tab.SETTINGS)
        idle()
        scrollTo(activity.findViewById(R.id.cardVera))
        idle()
        capture("mobile_reglages_ma_voiture_nuit.png")
        controller.pause().stop().destroy()
    }

    /** Vera 0.77 : marque, modèle et année grisés, rien n'est envoyé, le choix reste sur le téléphone. */
    @Test
    fun `Vera trop ancienne garde tout sur le telephone`() {
        VeraVersion.keep(app, "0.77.0")
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        CarSheet.show(activity, activity)
        idle()
        val dialog = ShadowDialog.getLatestDialog()
        val row = dialog.findViewById<LinearLayout>(R.id.carModelRow)
        val make = row.getChildAt(0).findViewById<EditText>(R.id.fieldInput)
        assertFalse(make.isEnabled)
        assertEquals("", make.text.toString())
        dialog.findViewById<View>(R.id.carColors).let { (it as LinearLayout).getChildAt(4) }
            .let { (it as LinearLayout).getChildAt(0).performClick() }
        dialog.findViewById<View>(R.id.sheetSave).performClick()
        idle()
        assertTrue(ChangeQueue.open(app).isEmpty())
        assertEquals(CarColor.BLEU, CarPrefs(app).color)
        controller.pause().stop().destroy()
    }

    /** Fait défiler l'écran jusqu'à [view] (la carte « Vera » est plus bas que l'écran). */
    private fun scrollTo(view: View) {
        var top = 0
        var current: View = view
        while (current.parent is View && current.parent !is ScrollView) {
            top += current.top
            current = current.parent as View
        }
        (current.parent as? ScrollView)?.scrollTo(0, top + current.top)
    }

    private fun file(name: String) = File("../app/build/outputs/roborazzi/$name").absoluteFile.also {
        it.parentFile?.mkdirs()
    }

    private fun capture(name: String) = captureScreenRoboImage(file(name))

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
}
