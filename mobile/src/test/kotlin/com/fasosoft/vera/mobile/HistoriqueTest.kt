package com.fasosoft.vera.mobile

import android.content.Intent
import android.os.Looper
import android.widget.LinearLayout
import android.widget.TextView
import com.fasosoft.vera.core.sync.DoneData
import com.fasosoft.vera.core.sync.TaskData
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.MonthReports
import com.fasosoft.vera.mobile.data.TaskHistory
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import java.time.Duration
import java.time.LocalDate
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

/** Dev Vera Mobile, Vera Mobile 0.22 : historique des entretiens envoyé par Vera 0.82 (demande 4). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-port-night-xhdpi")
class HistoriqueTest {
    private val app = RuntimeEnvironment.getApplication()
    private val today = LocalDate.of(2026, 12, 15)
    private val oil = TaskData(
        "oil",
        "Vidange",
        10_000,
        12,
        lastKm = 148_012,
        lastDate = "2026-12-03",
        history = listOf(
            DoneData("2026-12-03", 148_012),
            DoneData("2026-06-12", 138_400),
            DoneData("2025-11-20", 128_300),
            DoneData("2025-03-18", 119_200),
        ),
    )

    @Test
    fun `chaque fois, l ecart avec la precedente et la moyenne`() {
        val lines = TaskHistory.lines(oil)
        assertEquals(4, lines.size)
        assertEquals(9_612, lines[0].gapKm)
        assertEquals(5L, lines[0].gapMonths)
        assertEquals(null, lines[3].gapKm)
        assertEquals("3 déc. · 148 012 km", TaskHistory.title(lines[0], today))
        assertEquals("20 nov. 2025 · 128 300 km", TaskHistory.title(lines[2], today))
        assertEquals("9 612 km et 5 mois après la précédente", TaskHistory.gap(lines[0]))
        assertEquals("", TaskHistory.gap(lines[3]))
        assertEquals(9_604 to 6L, TaskHistory.average(lines))
        val old = TaskHistory.lines(oil.copy(history = emptyList()))
        assertEquals(1, old.size)
        assertEquals(148_012, old[0].km)
    }

    @Test
    fun `le bilan du mois compte toutes les fois`() {
        val twice = oil.copy(history = listOf(DoneData("2026-12-14", 149_000), DoneData("2026-12-03", 148_012)))
        val report = MonthReports.of(today, emptyList(), emptyList(), listOf(twice))
        assertEquals(listOf(LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 14)), report.done.map { it.date })
    }

    @Test
    fun `ecran d un entretien avec son historique`() {
        AppPrefs(app).motion = false
        Essais.associer(app)
        val vera = Essais.vera()
        CopyStore.use(
            Essais.copie(vera.copy(tasks = listOf(oil) + vera.tasks.drop(1))),
            System.currentTimeMillis(),
            app,
        )
        val intent = Intent(app, TaskActivity::class.java).putExtra(TaskActivity.EXTRA_TASK, "oil")
        val controller = Robolectric.buildActivity(TaskActivity::class.java, intent).setup()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        val activity = controller.get()
        val history = activity.findViewById<LinearLayout>(R.id.history)
        val title = history.findViewById<TextView>(R.id.cardTitle).text.toString()
        assertTrue(title, title.startsWith("Historique · faite 4 fois"))
        assertEquals(4, history.findViewById<LinearLayout>(R.id.cardRows).childCount)
        captureScreenRoboImage(File("../app/build/outputs/roborazzi/mobile_entretien_historique_nuit.png").absoluteFile)
        controller.pause().stop().destroy()
    }
}
