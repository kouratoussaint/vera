package com.fasosoft.vera.device

import android.view.KeyEvent
import com.fasosoft.vera.feature.assistant.AssistantReply
import com.fasosoft.vera.launcher.SyuMusic
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Son, radio, téléphone et bloc musique contre un autoradio simulé (v0.41). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutoradioTest {
    private val radio = SimulatedAutoradio()
    private val context get() = org.robolectric.RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        Autoradio.current = radio
        radio.start(context)
    }

    @After
    fun tearDown() {
        radio.push(Autoradio.BT, Syu.U_PHONE_STATE, intArrayOf(0))
        Autoradio.current = SyuToolkit
    }

    @Test
    fun `le démarrage relie l'autoradio après les suivis`() {
        assertTrue(radio.connected)
    }

    @Test
    fun `le volume monte de 3 par le service de l'autoradio`() {
        radio.set(Autoradio.SOUND, Syu.U_SOUND_VOL, 20)
        DeviceControl.perform(context, AssistantReply.Action.Device("volume-plus"))
        assertEquals(
            SimulatedAutoradio.Command(Autoradio.SOUND, Syu.C_SOUND_VOL, listOf(23), emptyList()),
            radio.commands.last(),
        )
    }

    @Test
    fun `une fréquence dite choisit la radio puis la fréquence`() {
        DeviceControl.perform(
            context,
            AssistantReply.Action.Device(com.fasosoft.vera.feature.assistant.DeviceCommands.FREQUENCY, 96.4),
        )
        assertEquals(listOf(Syu.APP_RADIO), radio.commands[0].ints)
        assertEquals(Autoradio.MAIN, radio.commands[0].module)
        assertEquals(listOf(Syu.RADIO_FREQ_DIRECT, 9640), radio.commands[1].ints)
    }

    @Test
    fun `la radio déjà choisie n'est pas rechoisie`() {
        radio.set(Autoradio.MAIN, Syu.U_APP_ID, Syu.APP_RADIO)
        DeviceControl.perform(context, AssistantReply.Action.Device("station-suivante"))
        assertEquals(1, radio.commands.size)
        assertEquals(Syu.C_RADIO_NEXT, radio.commands.single().code)
    }

    @Test
    fun `un autoradio muet ne reçoit rien et Vera le dit`() {
        radio.available = false
        val said = DeviceControl.perform(context, AssistantReply.Action.Device("station-suivante"))
        assertTrue(radio.commands.isEmpty())
        assertTrue(said.isNotBlank())
    }

    @Test
    fun `le répertoire reste en mémoire et s'efface à la déconnexion`() {
        radio.push(Autoradio.BT, Syu.U_PHONE_STATE, intArrayOf(2))
        // Téléphone relié, répertoire vide : Vera le demande
        assertEquals(Syu.C_DOWNLOAD_BOOK, radio.commands.last().code)
        radio.push(Autoradio.BT, Syu.U_BOOK, strings = arrayOf("Moussa Ouédraogo", "+226 70 12 34 56"))
        radio.push(Autoradio.BT, Syu.U_BOOK, strings = arrayOf("Maman", "76543210"))
        assertEquals("Moussa Ouédraogo", PhoneBook.find("moussa")?.name)
        assertEquals("Maman", PhoneBook.nameFor("0022676543210"))
        assertEquals(true, PhoneBook.connected)

        radio.push(Autoradio.BT, Syu.U_PHONE_STATE, intArrayOf(0))
        assertTrue(PhoneBook.isEmpty)
        assertEquals(false, PhoneBook.connected)
    }

    @Test
    fun `une fiche trop longue est coupée`() {
        radio.push(Autoradio.BT, Syu.U_PHONE_STATE, intArrayOf(2))
        radio.push(Autoradio.BT, Syu.U_BOOK, strings = arrayOf("A".repeat(5_000), "70123456"))
        val name = PhoneBook.nameFor("70123456")
        assertNotNull(name)
        assertEquals(200, name!!.length)
    }

    @Test
    fun `appeler un contact passe par le module Bluetooth`() {
        radio.push(Autoradio.BT, Syu.U_PHONE_STATE, intArrayOf(2))
        radio.push(Autoradio.BT, Syu.U_BOOK, strings = arrayOf("Awa", "70111111"))
        PhoneControl.perform(context, AssistantReply.Action.Phone("appeler", name = "awa"))
        val dial = radio.commands.last()
        assertEquals(Syu.C_DIAL, dial.code)
        assertEquals(listOf("70111111"), dial.strings)
    }

    @Test
    fun `la station de radio arrive dans le bloc musique`() {
        radio.set(Autoradio.MAIN, Syu.U_APP_ID, Syu.APP_RADIO)
        radio.set(Autoradio.RADIO, Syu.U_RADIO_FREQ, 9640)
        radio.push(Autoradio.RADIO, Syu.U_RADIO_PS, strings = arrayOf("Savane FM"))
        assertEquals(UnitMedia.RADIO_PACKAGE, SyuMusic.track?.packageName)
        assertEquals("Savane FM", SyuMusic.track?.title)
        assertNotNull(SyuMusic.track?.artist)
    }

    @Test
    fun `la musique du téléphone arrive dans le bloc musique et se pilote`() {
        radio.set(Autoradio.MAIN, Syu.U_APP_ID, Syu.APP_BLUETOOTH)
        radio.push(Autoradio.BT, Syu.U_BT_ARTIST, strings = arrayOf("Floby"))
        radio.push(Autoradio.BT, Syu.U_BT_TITLE, strings = arrayOf("Yafa"))
        assertEquals("Yafa", SyuMusic.track?.title)
        assertEquals("Floby", SyuMusic.track?.artist)
        assertTrue(SyuMusic.command(context, KeyEvent.KEYCODE_MEDIA_NEXT))
        assertEquals(
            SimulatedAutoradio.Command(Autoradio.BT, Syu.C_BT_NEXT, emptyList(), emptyList()),
            radio.commands.last(),
        )
    }

    @Test
    fun `une autre source vide le bloc musique de la radio`() {
        radio.set(Autoradio.MAIN, Syu.U_APP_ID, Syu.APP_RADIO)
        radio.set(Autoradio.RADIO, Syu.U_RADIO_FREQ, 9640)
        radio.push(Autoradio.RADIO, Syu.U_RADIO_PS, strings = arrayOf("Savane FM"))
        radio.push(Autoradio.MAIN, Syu.U_APP_ID, intArrayOf(Syu.APP_PLAYER))
        assertNull(SyuMusic.track)
        assertFalse(UnitMedia.command(null, KeyEvent.KEYCODE_MEDIA_NEXT))
    }
}
