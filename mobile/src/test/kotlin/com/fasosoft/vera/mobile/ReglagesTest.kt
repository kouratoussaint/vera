package com.fasosoft.vera.mobile

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.content.res.Configuration
import android.os.Looper
import android.view.View
import android.widget.TextView
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.pairing.LinkState
import com.fasosoft.vera.mobile.screens.NightSheet
import com.fasosoft.vera.mobile.ui.NightMode
import com.fasosoft.vera.mobile.ui.Tab
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import java.time.Duration
import org.junit.After
import org.junit.Assert.assertEquals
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

/** Vera Mobile 0.8 : mode nuit de l'appli, synchroniser depuis l'accueil, Bluetooth désactivé. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-port-night-xhdpi")
class ReglagesTest {
    private val app = RuntimeEnvironment.getApplication()

    @Before
    fun prepare() {
        AppPrefs(app).motion = false
        Essais.associer(app)
        CopyStore.use(Essais.copie(), System.currentTimeMillis() - TWO_MINUTES, app)
        bluetooth(on = true)
    }

    @After
    fun range() {
        AppPrefs(app).night = NightMode.AUTO
        bluetooth(on = true)
    }

    @Test
    fun `automatique suit le telephone`() {
        assertEquals(Configuration.UI_MODE_NIGHT_YES, night(MainActivity::class.java))
    }

    @Test
    fun `toujours jour meme si le telephone est en nuit`() {
        AppPrefs(app).night = NightMode.DAY
        assertEquals(Configuration.UI_MODE_NIGHT_NO, night(MainActivity::class.java))
        assertEquals(Configuration.UI_MODE_NIGHT_NO, night(EngineActivity::class.java))
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-port-notnight-xhdpi")
    fun `toujours nuit meme si le telephone est en jour`() {
        AppPrefs(app).night = NightMode.NIGHT
        assertEquals(Configuration.UI_MODE_NIGHT_YES, night(MainActivity::class.java))
        assertEquals(Configuration.UI_MODE_NIGHT_YES, night(PairingActivity::class.java))
    }

    @Test
    fun `fenetre du mode nuit puis accueil en jour`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.go(Tab.SETTINGS)
        NightSheet.show(activity, activity)
        idle()
        capture("mobile_mode_nuit_fenetre.png")
        ShadowDialog.getLatestDialog().dismiss()
        controller.pause().stop().destroy()
        AppPrefs(app).night = NightMode.DAY
        val day = Robolectric.buildActivity(MainActivity::class.java).setup()
        day.get().link.publish(LinkState.REACHED)
        idle()
        capture("mobile_accueil_force_jour.png")
        day.pause().stop().destroy()
    }

    @Test
    fun `icone de synchronisation sur l'accueil`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.headerSync).visibility)
        val sync = activity.findViewById<View>(R.id.headerChip)
        assertTrue(sync.hasOnClickListeners())
        activity.link.publish(LinkState.SEARCHING)
        assertTrue(!sync.isEnabled)
        activity.link.publish(LinkState.REACHED)
        assertTrue(sync.isEnabled)
        activity.go(Tab.FUEL)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.headerSync).visibility)
        controller.pause().stop().destroy()
    }

    @Test
    fun `Bluetooth desactive - bandeau, Activer ouvre la fenetre d'Android`() {
        shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        bluetooth(on = false)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertEquals(LinkState.BLUETOOTH_OFF, activity.link.state)
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.banner).visibility)
        assertEquals(activity.getString(R.string.chip_bluetooth_off), text(activity, R.id.headerState))
        val action = activity.findViewById<TextView>(R.id.bannerAction)
        assertEquals(activity.getString(R.string.bluetooth_turn_on), action.text.toString())
        idle()
        capture("mobile_bluetooth_desactive_nuit.png")
        action.performClick()
        val asked = shadowOf(activity).nextStartedActivityForResult
        assertEquals(BluetoothAdapter.ACTION_REQUEST_ENABLE, asked.intent.action)
        activity.go(Tab.SETTINGS)
        assertEquals(activity.getString(R.string.bluetooth_turn_on_short), text(activity, R.id.syncNow))
        controller.pause().stop().destroy()
    }

    @Test
    fun `Bluetooth desactive puis reactive - Vera est cherchee`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.link.publish(LinkState.REACHED)
        bluetooth(on = false)
        changed(BluetoothAdapter.STATE_OFF)
        assertEquals(LinkState.BLUETOOTH_OFF, activity.link.state)
        bluetooth(on = true)
        changed(BluetoothAdapter.STATE_ON)
        // Rallumé : Vera est cherchée de nouveau (ici sans secret lisible, d'où « associer de nouveau »)
        assertTrue(activity.link.state != LinkState.BLUETOOTH_OFF)
        controller.pause().stop().destroy()
    }

    private fun night(type: Class<out VeraActivity>): Int {
        val controller = Robolectric.buildActivity(type).create()
        val mode = controller.get().resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        controller.destroy()
        return mode
    }

    private fun bluetooth(on: Boolean) {
        val adapter = app.getSystemService(BluetoothManager::class.java).adapter
        shadowOf(adapter).setEnabled(on)
    }

    private fun changed(state: Int) {
        app.sendBroadcast(Intent(BluetoothAdapter.ACTION_STATE_CHANGED).putExtra(BluetoothAdapter.EXTRA_STATE, state))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun text(activity: MainActivity, id: Int) = activity.findViewById<TextView>(id).text.toString()

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

    private fun capture(name: String) {
        val file = File("../app/build/outputs/roborazzi/$name").absoluteFile
        file.parentFile?.mkdirs()
        captureScreenRoboImage(file)
    }

    private companion object {
        const val TWO_MINUTES = 120_000L
    }
}
