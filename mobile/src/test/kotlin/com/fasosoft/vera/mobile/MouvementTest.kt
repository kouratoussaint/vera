package com.fasosoft.vera.mobile

import android.os.Looper
import android.view.View
import com.fasosoft.vera.mobile.ui.Tab
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Mouvement en marche : onglets, synchronisation d'exemple, message qui part vers la droite. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-port-night-xhdpi")
class MouvementTest {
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
    fun `synchronisation d'exemple dans Reglages`() {
        AppPrefs(RuntimeEnvironment.getApplication()).motion = true
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.go(Tab.SETTINGS)
        idle(Duration.ofSeconds(1))
        activity.findViewById<View>(R.id.syncNow).performClick()
        idle(Duration.ofSeconds(2))
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.toast).visibility)
        controller.pause().stop().destroy()
    }

    private fun idle(duration: Duration) = shadowOf(Looper.getMainLooper()).idleFor(duration)
}
