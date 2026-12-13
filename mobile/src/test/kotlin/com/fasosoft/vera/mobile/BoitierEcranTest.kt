package com.fasosoft.vera.mobile

import android.os.Looper
import android.view.View
import com.fasosoft.vera.feature.obd.WifiAddress
import com.fasosoft.vera.mobile.scanner.Elm
import com.fasosoft.vera.mobile.scanner.RecordingStore
import com.fasosoft.vera.mobile.scanner.Scanner
import com.fasosoft.vera.mobile.scanner.ScannerPrefs
import com.fasosoft.vera.mobile.scanner.ScannerState
import com.fasosoft.vera.mobile.scanner.ScannerTarget
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Captures de l'écran Boîtier OBD (Vera Mobile 0.9), en très grand pour voir toute la page. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h2000dp-port-night-xhdpi")
class BoitierEcranTest {
    private val app = RuntimeEnvironment.getApplication()
    private val opener = Scanner.opener

    private class Car : Elm {
        override fun send(command: String): String {
            Thread.sleep(2)
            return mapOf(
                "0100" to "4100BE3EB811\r>",
                "0105" to "41057B\r>",
                "010C" to "410C0D48\r>",
                "010D" to "410D32\r>",
                "0104" to "410440\r>",
                "0110" to "41100190\r>",
                "ATRV" to "14.1V\r>",
                "0101" to "410182076500\r>",
                "0106" to "410685\r>",
                "0107" to "41077E\r>",
                "010B" to "410B21\r>",
                "010E" to "410E90\r>",
                "010F" to "410F48\r>",
                "0111" to "411133\r>",
                "0114" to "41145AFF\r>",
                "0115" to "41154080\r>",
                "03" to "430203010420\r>",
            )[command] ?: "NO DATA\r>"
        }

        override fun close() = Unit
    }

    @After
    fun range() {
        Scanner.disconnect()
        until { Scanner.status.state == ScannerState.IDLE }
        Scanner.opener = opener
        ScannerPrefs(app).recorded = emptySet()
        AppPrefs(app).motion = true
    }

    @Test
    fun ecran() {
        AppPrefs(app).motion = false
        Scanner.pollMs = 30L
        RecordingStore.dir(app).listFiles()?.forEach { it.delete() }
        ScannerPrefs(app).recorded = setOf(0x11)
        val controller = Robolectric.buildActivity(ScannerActivity::class.java).setup()
        val activity = controller.get()
        idle()
        capture(activity, "mobile_boitier_wifi_nuit.png")

        Scanner.opener = { _, _ -> Car() }
        Scanner.connect(app, ScannerTarget(true, WifiAddress.common.first(), null, null))
        until { Scanner.status.state == ScannerState.LIVE }
        Scanner.record(app, true)
        until { (Scanner.recording?.points ?: 0) >= 4 }
        Scanner.record(app, false)
        Scanner.record(app, true)
        Scanner.readCodes()
        until { Scanner.status.codes != null }
        idle()
        assertEquals(View.GONE, activity.findViewById<View>(R.id.kind).visibility)
        assertTrue(activity.findViewById<View>(R.id.record).isEnabled)
        capture(activity, "mobile_boitier_direct_nuit.png")
        activity.findViewById<View>(R.id.allToggle).performClick()
        until { Scanner.status.values.size >= 12 }
        activity.findViewById<View>(R.id.codesCard).visibility = View.GONE
        activity.findViewById<View>(R.id.recordCard).visibility = View.GONE
        idle()
        capture(activity, "mobile_boitier_valeurs_nuit.png")
        controller.pause().stop().destroy()
    }

    private fun capture(activity: ScannerActivity, name: String) {
        val file = File("../app/build/outputs/roborazzi/$name").absoluteFile
        file.parentFile?.mkdirs()
        activity.window.decorView.captureRoboImage(file)
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun until(done: () -> Boolean) {
        repeat(STEPS) {
            idle()
            if (done()) return
            Thread.sleep(STEP_MS)
        }
        idle()
        assertTrue("attente trop longue : ${Scanner.status}", done())
    }

    private companion object {
        const val STEPS = 250
        const val STEP_MS = 20L
    }
}
