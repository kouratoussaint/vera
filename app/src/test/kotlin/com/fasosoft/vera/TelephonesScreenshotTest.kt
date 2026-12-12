package com.fasosoft.vera

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Looper
import android.view.View
import com.fasosoft.vera.core.sync.PairingCode
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.phone.PairedPhones
import com.fasosoft.vera.phone.PairingAsk
import com.fasosoft.vera.phone.PhonePairing
import com.fasosoft.vera.phone.PhonesActivity
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.SettingsActivity
import com.fasosoft.vera.ui.VeraTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v0.69 : « Téléphones associés » d'après la maquette 11, en Aurore de nuit à 1280 × 800 : au repos
 * avec deux téléphones, QR code et compte à rebours, confirmation du code à 6 chiffres,
 * « Retirer ? », bouton bloqué en roulant, et la tuile dans le hub des Réglages.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-mdpi")
class TelephonesScreenshotTest {
    private val context = RuntimeEnvironment.getApplication()
    private val codes = mutableListOf<PairingCode>()

    @After
    fun clean() {
        codes.forEach { PairedPhones.remove(context, it.pairId) }
        VeraState.updateSpeed(com.fasosoft.vera.service.LiveSpeed())
        VeraPreferences(context).drivingMode = true
    }

    @Test
    fun repos() {
        twoPhones()
        capture(Intent(context, PhonesActivity::class.java), "ecran_telephones.png")
    }

    @Test
    fun qrCode() {
        shadowOf(BluetoothAdapter.getDefaultAdapter()).setEnabled(true)
        val intent = Intent(context, PhonesActivity::class.java).putExtra(PhonesActivity.EXTRA_PAIR, true)
        capture(intent, "ecran_telephones_qr.png")
        // Le QR code est en attente, il ne compte pas parmi les associés
        assertEquals(0, PairedPhones.list(context).count { !it.pending })
        PairedPhones.list(context).forEach { PairedPhones.remove(context, it.pairId) }
    }

    @Test
    fun codeAConfirmer() {
        twoPhones()
        PhonePairing.begin(PairingAsk("0011223344556677", "Redmi Note 12", "482913"))
        capture(Intent(context, PhonesActivity::class.java), "ecran_telephones_code.png")
        PhonePairing.finish(com.fasosoft.vera.phone.PairingEnd.Refused("Redmi Note 12", "non"))
    }

    @Test
    fun retirer() {
        twoPhones()
        capture(Intent(context, PhonesActivity::class.java), "ecran_telephones_retirer.png") {
            it.findViewById<View>(R.id.phoneRemove).performClick()
        }
    }

    @Test
    fun enRoulant() {
        twoPhones()
        // Sans le mode conduite (sinon son écran couvre tout) : le bouton se bloque
        VeraPreferences(context).drivingMode = false
        VeraState.updateSpeed(com.fasosoft.vera.service.LiveSpeed(speedKmh = 52))
        capture(Intent(context, PhonesActivity::class.java), "ecran_telephones_roule.png")
    }

    /** v0.71 : « Reçu des téléphones » : un plein appliqué, un réglage refusé, un plein qui attend l'arrêt. */
    @Test
    fun recuDesTelephones() {
        twoPhones()
        VeraState.init(context)
        val today = java.time.LocalDate.now().toString()
        val fill = com.fasosoft.vera.core.sync.FuelEntryChange(today, 148_400, 38.0, 32_300)
        fun fuel(value: com.fasosoft.vera.core.sync.FuelEntryChange) = com.fasosoft.vera.core.sync.ChangeSync.change(
            com.fasosoft.vera.core.sync.ChangeKinds.FUEL_ENTRY,
            value,
            com.fasosoft.vera.core.sync.FuelEntryChange.serializer(),
            System.currentTimeMillis(),
        )
        val applied = com.fasosoft.vera.phone.PhoneChanges.receive(context, fuel(fill))
        assertEquals(com.fasosoft.vera.core.sync.ChangeStates.APPLIED, applied.state)
        val internet = com.fasosoft.vera.core.sync.ChangeSync.change(
            com.fasosoft.vera.core.sync.ChangeKinds.SETTING,
            com.fasosoft.vera.core.sync.SettingChange("internet", kotlinx.serialization.json.JsonPrimitive(true)),
            com.fasosoft.vera.core.sync.SettingChange.serializer(),
            System.currentTimeMillis(),
        )
        assertEquals(
            com.fasosoft.vera.core.sync.ChangeStates.FORBIDDEN,
            com.fasosoft.vera.phone.PhoneChanges.receive(context, internet).reason,
        )
        VeraPreferences(context).drivingMode = false
        VeraState.updateSpeed(com.fasosoft.vera.service.LiveSpeed(speedKmh = 52))
        val waiting = fuel(fill.copy(km = 148_700, liters = 12.5, amount = null))
        assertEquals(
            com.fasosoft.vera.core.sync.ChangeStates.QUEUED,
            com.fasosoft.vera.phone.PhoneChanges.receive(context, waiting).state,
        )
        capture(Intent(context, PhonesActivity::class.java), "ecran_telephones_recu.png")
    }

    @Test
    fun hubDesReglages() {
        twoPhones()
        capture(Intent(context, SettingsActivity::class.java), "ecran_reglages_dix_tuiles.png")
    }

    private fun twoPhones() {
        listOf("Galaxy A14", "Téléphone de Toussaint").forEach { name ->
            val code = PairingCode.create("Vera", null, "CAR-KIT")
            PairedPhones.create(context, code)
            PairedPhones.seen(context, code.pairId, name)
            codes += code
        }
    }

    private fun capture(intent: Intent, file: String, before: (View) -> Unit = {}) {
        VeraPreferences(context).theme = VeraTheme.AURORE
        VeraState.updateTheme(VeraTheme.AURORE)
        val type = if (intent.component?.className == PhonesActivity::class.java.name) {
            PhonesActivity::class.java
        } else {
            SettingsActivity::class.java
        }
        val controller = Robolectric.buildActivity(type, intent).setup()
        idle()
        val root = controller.get().window.decorView
        before(root)
        idle()
        root.measure(
            View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, WIDTH, HEIGHT)
        root.captureRoboImage(file)
        controller.pause().stop().destroy()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private companion object {
        const val WIDTH = 1280
        const val HEIGHT = 800
    }
}
