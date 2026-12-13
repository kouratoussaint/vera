package com.fasosoft.vera.mobile

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import com.fasosoft.vera.core.sync.ChangeKinds
import com.fasosoft.vera.mobile.changes.ChangeQueue
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.pairing.LinkState
import com.fasosoft.vera.mobile.ui.Tab
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Mouvement en marche : onglets, message qui part vers la droite, bandeau de liaison, association. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-port-night-xhdpi")
class MouvementTest {
    @Before
    fun associer() {
        Essais.associer(RuntimeEnvironment.getApplication())
        CopyStore.use(Essais.copie())
    }

    @Test
    fun `le message part vers la droite sans fondu`() {
        AppPrefs(RuntimeEnvironment.getApplication()).motion = true
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        Tab.entries.forEach { activity.go(it) }
        activity.go(Tab.HOME)
        val toast = activity.findViewById<View>(R.id.toast)
        activity.toast("Plein envoyé à Vera")
        assertEquals(View.VISIBLE, toast.visibility)
        idle(Duration.ofSeconds(4))
        // Parti en glissant vers la droite (décalé d'au moins sa largeur), jamais en fondu
        assertEquals(View.GONE, toast.visibility)
        assertTrue(toast.translationX >= toast.width)
        assertEquals(1f, toast.alpha)
        assertEquals(0f, toast.translationY)
        controller.pause().stop().destroy()
    }

    @Test
    fun `bandeau hors de portee puis Vera reliee`() {
        AppPrefs(RuntimeEnvironment.getApplication()).motion = true
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val banner = activity.findViewById<View>(R.id.banner)
        val content = activity.findViewById<View>(R.id.content)
        activity.link.publish(LinkState.OUT_OF_RANGE)
        assertEquals(View.VISIBLE, banner.visibility)
        assertEquals(0.6f, content.alpha)
        activity.link.publish(LinkState.STILL_OUT)
        idle(Duration.ofSeconds(1))
        assertEquals(0f, banner.translationX)
        activity.link.publish(LinkState.REACHED)
        assertEquals(View.GONE, banner.visibility)
        assertEquals(1f, content.alpha)
        controller.pause().stop().destroy()
    }

    @Test
    fun `sans Vera associee, l'appli ouvre l'association`() {
        PairingStore.forget(RuntimeEnvironment.getApplication())
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val next = shadowOf(controller.get()).nextStartedActivity
        assertEquals(PairingActivity::class.java.name, next.component?.className)
        assertTrue(controller.get().isFinishing)
    }

    @Test
    fun `retour a l'onglet precedent puis double appui pour quitter`() {
        AppPrefs(RuntimeEnvironment.getApplication()).motion = false
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.go(Tab.FUEL)
        activity.go(Tab.SETTINGS)
        activity.onBackPressedDispatcher.onBackPressed()
        assertEquals(activity.getString(R.string.tab_fuel), title(activity))
        activity.onBackPressedDispatcher.onBackPressed()
        assertEquals(activity.getString(R.string.app_name), title(activity))
        activity.onBackPressedDispatcher.onBackPressed()
        assertFalse(activity.isFinishing)
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.toast).visibility)
        activity.onBackPressedDispatcher.onBackPressed()
        assertTrue(activity.isFinishing)
        controller.pause().stop().destroy()
    }

    @Test
    fun `un plein saisi part dans la file`() {
        val app = RuntimeEnvironment.getApplication()
        ChangeQueue.clear(app)
        AppPrefs(app).motion = false
        val controller = Robolectric.buildActivity(FuelEntryActivity::class.java).setup()
        val activity = controller.get()
        val inputs = mutableListOf<EditText>()
        fun collect(view: View) {
            if (view is EditText) inputs += view
            if (view is ViewGroup) (0 until view.childCount).forEach { collect(view.getChildAt(it)) }
        }
        collect(activity.findViewById(R.id.formFields))
        inputs[0].setText("38,5")
        inputs[1].setText("32 300")
        activity.findViewById<View>(R.id.formSave).performClick()
        idle(Duration.ofSeconds(1))
        val change = ChangeQueue.open(app).single().change
        assertEquals(ChangeKinds.FUEL_ENTRY, change.kind)
        assertTrue(change.payload.toString().contains("38.5"))
        assertTrue(activity.isFinishing)
        ChangeQueue.clear(app)
    }

    private fun title(activity: MainActivity) = activity.findViewById<TextView>(R.id.headerTitle).text.toString()

    private fun idle(duration: Duration) = shadowOf(Looper.getMainLooper()).idleFor(duration)
}
