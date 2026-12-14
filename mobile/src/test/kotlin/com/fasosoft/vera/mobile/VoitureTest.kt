package com.fasosoft.vera.mobile

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Looper
import android.provider.DocumentsContract
import com.fasosoft.vera.core.sync.BackupDownload
import com.fasosoft.vera.core.sync.SyncMessage
import com.fasosoft.vera.mobile.backup.BackupStore
import com.fasosoft.vera.mobile.car.CarColor
import com.fasosoft.vera.mobile.car.CarModels
import com.fasosoft.vera.mobile.car.CarPhoto
import com.fasosoft.vera.mobile.car.CarPrefs
import com.fasosoft.vera.mobile.car.CarShape
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.report.PhoneSave
import com.fasosoft.vera.mobile.screens.BackupSheet
import com.fasosoft.vera.mobile.screens.CarSheet
import com.fasosoft.vera.mobile.screens.IconChoice
import com.fasosoft.vera.mobile.screens.ReportSheet
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import java.time.Duration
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
 * Dev Vera Mobile, Vera Mobile 0.12 : la voiture d'après le modèle (planche MobileVoitureAuto),
 * « Ma voiture », « Enregistrer sur le téléphone » (planche MobileEnregistrer) et les icônes ajoutées.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-port-night-xhdpi")
class VoitureTest {
    private val app = RuntimeEnvironment.getApplication()

    @Before
    fun calme() {
        AppPrefs(app).motion = false
        Essais.associer(app)
        CopyStore.use(Essais.copie(), System.currentTimeMillis(), app)
        reset()
    }

    @After
    fun reset() {
        val prefs = CarPrefs(app)
        prefs.shape = null
        prefs.color = CarColor.BLANC
        prefs.photo.delete()
        BackupStore.clear(app)
    }

    @Test
    fun `le modele du nom donne la silhouette`() {
        fun shape(name: String) = CarModels.guess(name)?.shape
        assertEquals(CarShape.BERLINE, shape("Toyota Corolla LE 2014"))
        assertEquals("Corolla", CarModels.guess("Toyota Corolla LE 2014")?.shown)
        assertEquals(CarShape.SUV, shape("Toyota Corolla Cross 2022"))
        assertEquals(CarShape.BREAK, shape("Toyota Corolla Touring"))
        assertEquals(CarShape.BREAK, shape("Peugeot 308 SW"))
        assertEquals(CarShape.CITADINE, shape("Peugeot 308"))
        assertEquals(CarShape.PICKUP, shape("Toyota Hilux double cabine"))
        assertEquals(CarShape.PICKUP, shape("Isuzu D-Max"))
        assertEquals(CarShape.SUV, shape("Toyota C-HR hybride"))
        assertEquals(CarShape.SUV, shape("Land Cruiser Prado"))
        assertEquals(CarShape.CITADINE, shape("Kia Rio 2016"))
        assertEquals(CarShape.UTILITAIRE, shape("Mercedes Sprinter 313"))
        assertEquals(CarShape.MONOSPACE, shape("Toyota Sienna"))
        assertEquals(CarShape.SUV, shape("Hyundai Tucson · 11 GH 4521"))
        assertNull(shape("Ma voiture"))
        assertNull(shape(""))
        assertNull(CarModels.guess(null))
    }

    @Test
    fun `choix a la main, couleur et berline par defaut`() {
        val prefs = CarPrefs(app)
        val auto = prefs.look("Toyota Corolla 2014")
        assertEquals(CarShape.BERLINE, auto.shape)
        assertEquals(CarColor.BLANC, auto.color)
        assertFalse(auto.chosen)
        assertEquals(CarShape.BERLINE, prefs.look("Nom libre").shape)
        assertNull(prefs.look("Nom libre").guess)
        prefs.shape = CarShape.SUV
        prefs.color = CarColor.ROUGE
        val chosen = prefs.look("Toyota Corolla 2014")
        assertEquals(CarShape.SUV, chosen.shape)
        assertEquals(CarColor.ROUGE, chosen.color)
        assertTrue(chosen.chosen)
        assertEquals(Color.rgb(0xE2, 0x55, 0x55), CarColor.ROUGE.top)
        assertEquals(null, CarShape.PICKUP.pillar)
        assertEquals(listOf(78f, 242f), CarShape.BERLINE.wheels)
    }

    @Test
    fun `photo reduite par puissances de deux`() {
        assertEquals(1, CarPhoto.sample(1200, 1600))
        assertEquals(2, CarPhoto.sample(4000, 1600))
        assertEquals(4, CarPhoto.sample(8000, 1600))
        assertEquals(1, CarPhoto.sample(0, 1))
    }

    @Test
    fun `enregistrer ouvre Android sur Telechargements et copie le fichier`() {
        val intent = PhoneSave.Contract("text/csv").createIntent(app, "obd-2026-12-14.csv")
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, intent.action)
        assertEquals("text/csv", intent.type)
        assertEquals("obd-2026-12-14.csv", intent.getStringExtra(Intent.EXTRA_TITLE))
        assertEquals(
            PhoneSave.DOWNLOADS,
            intent.getParcelableExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri::class.java),
        )

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val source = File(app.cacheDir, "essai.csv").apply { writeText("heure;vitesse\n10:23:26;48\n") }
        val target = File(app.cacheDir, "copie.csv")
        var result: Boolean? = null
        PhoneSave.save(activity, source, "text/csv") { result = it }
        val asked = shadowOf(activity).nextStartedActivityForResult
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, asked.intent.action)
        shadowOf(
            activity,
        ).receiveResult(asked.intent, android.app.Activity.RESULT_OK, Intent().setData(Uri.fromFile(target)))
        until { result != null }
        assertEquals(true, result)
        assertEquals(source.readText(), target.readText())
        controller.pause().stop().destroy()
    }

    @Test
    fun `icones des echeances et des valeurs`() {
        assertEquals(R.drawable.ic_vm_oil, IconChoice.deadline("Vidange", paper = false))
        assertEquals(R.drawable.ic_vm_inspection, IconChoice.deadline("Visite technique", paper = true))
        assertEquals(R.drawable.ic_vm_shield, IconChoice.deadline("Assurance", paper = true))
        assertEquals(R.drawable.ic_vm_license, IconChoice.paper("Permis de conduire"))
        assertEquals(R.drawable.ic_vm_papers, IconChoice.paper("Carte grise"))
        assertEquals(R.drawable.ic_vm_tyre, IconChoice.deadline("Pneus", paper = false))
        assertEquals(R.drawable.ic_vm_brake, IconChoice.task("Plaquettes avant"))
        assertEquals(R.drawable.ic_vm_brake, IconChoice.task("Liquide de frein"))
        assertEquals(R.drawable.ic_vm_belt, IconChoice.task("Courroie de distribution"))
        assertEquals(R.drawable.ic_vm_air, IconChoice.task("Filtre à air"))
        assertEquals(R.drawable.ic_vm_oil, IconChoice.task("Niveau d’huile"))
        assertEquals(R.drawable.ic_vm_coolant, IconChoice.task("Liquide de refroidissement"))
        assertEquals(R.drawable.ic_vm_wiper, IconChoice.task("Lave-glace"))
        assertEquals(R.drawable.ic_vm_light, IconChoice.task("Feux et clignotants"))
        assertEquals(R.drawable.ic_vm_maintenance, IconChoice.task("Révision générale"))
        assertEquals(R.drawable.ic_vm_oil, IconChoice.pid(0x5C))
        assertEquals(R.drawable.ic_vm_injector, IconChoice.pid(0x07))
        assertNull(IconChoice.pid(0xA6))
    }

    /** Accueil avec la berline blanche, « Ma voiture », puis l'accueil avec une photo. */
    @Test
    fun captures() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        idle()
        capture("mobile_voiture_accueil_nuit.png")
        CarSheet.show(activity, activity)
        idle()
        capture("mobile_ma_voiture_nuit.png")
        ShadowDialog.getLatestDialog().dismiss()
        val prefs = CarPrefs(app)
        prefs.shape = CarShape.SUV
        prefs.color = CarColor.BLEU
        activity.refresh()
        idle()
        capture("mobile_voiture_suv_bleu_nuit.png")
        prefs.photo.parentFile?.mkdirs()
        val bitmap = Bitmap.createBitmap(800, 500, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(0x5B, 0x6F, 0xA8))
        }
        prefs.photo.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        activity.refresh()
        idle()
        capture("mobile_voiture_photo_nuit.png")
        controller.pause().stop().destroy()
    }

    /** Fenêtres « Enregistrer sur le téléphone » et « Partager » : rapport PDF et copie de la sauvegarde. */
    @Test
    fun `fenetres des fichiers`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val pdf = File(app.cacheDir, "vera-rapport-2026-12-14.pdf").apply { writeBytes(ByteArray(86_000)) }
        ReportSheet.show(activity, pdf, activity)
        idle()
        capture("mobile_enregistrer_rapport_nuit.png")
        ShadowDialog.getLatestDialog().dismiss()
        val info = SyncMessage.BackupInfo(
            true,
            name = "vera-sauvegarde-2026-12-13.vera",
            size = 1_250_000,
            sha256 = "abc",
            createdAt = System.currentTimeMillis(),
            chunks = 1,
        )
        BackupStore.store(app, BackupDownload.Complete(info, ByteArray(1_250_000)), now = 0L)
        BackupSheet.show(activity, activity)
        idle()
        capture("mobile_enregistrer_sauvegarde_nuit.png")
        controller.pause().stop().destroy()
    }

    private fun capture(name: String) {
        val file = File("../app/build/outputs/roborazzi/$name").absoluteFile
        file.parentFile?.mkdirs()
        captureScreenRoboImage(file)
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

    private fun until(done: () -> Boolean) {
        repeat(200) {
            if (done()) return
            Thread.sleep(10)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }
}
