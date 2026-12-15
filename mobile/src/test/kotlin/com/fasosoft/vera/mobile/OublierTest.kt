package com.fasosoft.vera.mobile

import android.content.Context
import android.content.Intent
import android.os.Looper
import android.widget.TextView
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.VeraVersion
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

/**
 * Dev Vera Mobile, Vera Mobile 0.17 : « Oublier cette Vera » demande d'abord à Vera (protocole 6)
 * de retirer ce téléphone, puis efface tout, qu'elle ait répondu ou non.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-port-night-xhdpi")
class OublierTest {
    private val app = RuntimeEnvironment.getApplication()
    private val default = Forget.remote

    @Before
    fun prepare() {
        AppPrefs(app).motion = false
        Essais.associer(app)
        CopyStore.use(Essais.copie(), System.currentTimeMillis(), app)
        VeraVersion.keep(app, "0.80.0")
    }

    @After
    fun reset() {
        Forget.remote = default
    }

    @Test
    fun `Vera retire le telephone, puis tout est efface`() {
        var asked = 0
        Forget.remote = {
            asked++
            true
        }
        val next = forgetFromHome()
        assertEquals(1, asked)
        assertEquals(PairingActivity::class.java.name, next.component?.className)
        assertTrue(next.getBooleanExtra(PairingActivity.EXTRA_FORGOTTEN, false))
        assertNull(app.getSharedPreferences("vera_mobile_association", Context.MODE_PRIVATE).getString("id", null))
        assertNull(VeraVersion.of(app))
        assertEquals(app.getString(R.string.forget_done_vera), pairingToast(next))
    }

    @Test
    fun `Vera hors de portee, tout est efface quand meme et le telephone le dit`() {
        Forget.remote = { false }
        val next = forgetFromHome()
        assertFalse(next.getBooleanExtra(PairingActivity.EXTRA_FORGOTTEN, true))
        assertNull(app.getSharedPreferences("vera_mobile_association", Context.MODE_PRIVATE).getString("id", null))
        assertEquals(app.getString(R.string.forget_done_phone), pairingToast(next))
    }

    @Test
    fun `sans association lisible, rien n est envoye`() {
        // Pas de coffre d'Android dans les essais : le secret est illisible, donc pas de liaison
        assertFalse(default(app))
    }

    private fun forgetFromHome(): Intent {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.forgetVera()
        var next: Intent? = null
        repeat(TRIES) {
            val started = shadowOf(activity).nextStartedActivity
            if (started?.component?.className == PairingActivity::class.java.name) next = started
            if (next == null || !activity.isFinishing) {
                Thread.sleep(PAUSE_MS)
                shadowOf(Looper.getMainLooper()).idle()
            }
        }
        assertTrue(activity.isFinishing)
        controller.pause().stop().destroy()
        return checkNotNull(next)
    }

    private fun pairingToast(intent: Intent): String {
        val controller = Robolectric.buildActivity(PairingActivity::class.java, intent).setup()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(PAUSE_MS))
        val text = controller.get().findViewById<TextView>(R.id.toastText).text.toString()
        controller.pause().stop().destroy()
        return text
    }

    private companion object {
        const val TRIES = 200
        const val PAUSE_MS = 10L
    }
}
