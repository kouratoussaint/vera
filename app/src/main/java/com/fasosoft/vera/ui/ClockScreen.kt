package com.fasosoft.vera.ui

import android.app.Activity
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import com.fasosoft.vera.databinding.LayoutClockBinding
import com.fasosoft.vera.feature.greeting.GreetingBuilder
import com.fasosoft.vera.feature.speed.ScreenSaver
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Écran de veille horloge (F31) : grande heure et date sur fond noir, à l'arrêt, après deux
 * minutes sans toucher l'écran. Un toucher le referme ; l'heure change de place chaque minute.
 */
class ClockScreen(private val binding: LayoutClockBinding, private val greetings: GreetingBuilder) {
    private var lastTouch = SystemClock.elapsedRealtime()

    init {
        binding.root.setOnClickListener {
            touched()
            binding.root.visibility = View.GONE
            fullscreen(false)
        }
    }

    /**
     * La barre d'état de l'autoradio reste visible sur les écrans de Vera (v0.22) ; seul l'écran de
     * veille la cache, le temps de son affichage.
     */
    private fun fullscreen(on: Boolean) {
        val window = (binding.root.context as? Activity)?.window ?: return
        if (on) {
            window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        }
    }

    /** Tout toucher ou toute touche repousse l'écran de veille. */
    fun touched() {
        lastTouch = SystemClock.elapsedRealtime()
    }

    fun render(enabled: Boolean, speedKmh: Int?, driving: Boolean) {
        val show = ScreenSaver.shouldShow(enabled, SystemClock.elapsedRealtime(), lastTouch, speedKmh, driving)
        if ((binding.root.visibility == View.VISIBLE) != show) fullscreen(show)
        binding.root.visibility = if (show) View.VISIBLE else View.GONE
        if (!show) return
        val now = LocalDateTime.now()
        binding.clockTime.text = now.format(TIME)
        binding.clockDate.text = greetings.dateWords(now.toLocalDate()).replaceFirstChar(Char::titlecase)
        // Place libre une fois l'horloge mesurée ; décalage nouveau à chaque minute
        binding.root.post {
            val freeX = binding.root.width - binding.clockBlock.width
            val freeY = binding.root.height - binding.clockBlock.height
            val minute = now.toLocalDate().toEpochDay() * MINUTES_PER_DAY + now.hour * MINUTES_PER_HOUR + now.minute
            val (x, y) = ScreenSaver.offset(minute, freeX, freeY)
            binding.clockBlock.translationX = x.toFloat()
            binding.clockBlock.translationY = y.toFloat()
        }
    }

    private companion object {
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        const val MINUTES_PER_HOUR = 60
        const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR
    }
}
