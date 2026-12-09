package com.fasosoft.vera.listening

import android.Manifest
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.databinding.ActivityListeningBinding
import com.fasosoft.vera.service.ListeningState
import com.fasosoft.vera.service.MicrophonePermission
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.service.VeraState
import kotlinx.coroutines.launch

/**
 * Écran « Vera écoute » (maquette) : affiche l'écoute menée par le service.
 * Ouvert par le bouton « Parler à Vera », la commande au volant, le bouton d'assistant de l'appareil
 * ou le mot de réveil « Vera ».
 */
class ListeningActivity : ComponentActivity() {
    private lateinit var binding: ActivityListeningBinding
    private var pulse: ObjectAnimator? = null
    private var sawSession = false

    private val microphonePermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) VeraService.listen(this) else showState(R.string.listening_need_mic, retry = true)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityListeningBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.cancel.setOnClickListener {
            VeraService.cancelListening(this)
            finish()
        }
        binding.retry.setOnClickListener { listen() }
        pulse = ObjectAnimator.ofFloat(binding.pulseRing, View.ALPHA, PULSE_MIN_ALPHA, 1f).apply {
            duration = PULSE_MS
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
        }
        if (savedInstanceState == null) listen()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { VeraState.listening.collect(::render) }
        }
    }

    private fun listen() {
        if (MicrophonePermission.granted(this)) {
            VeraService.listen(this)
        } else {
            microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun render(state: ListeningState) {
        val active = state is ListeningState.Preparing || state is ListeningState.Listening
        if (active) {
            sawSession = true
            pulse?.takeUnless { it.isStarted }?.start()
        } else {
            stopPulse()
        }
        when (state) {
            ListeningState.Preparing -> showState(R.string.listening_preparing, retry = false)
            is ListeningState.Listening -> {
                showState(R.string.listening_title, retry = false)
                showHeard(state.partial)
            }
            // Un résultat ne ferme l'écran que s'il vient de l'écoute affichée ici
            is ListeningState.Heard -> if (sawSession) {
                showHeard(state.text)
                binding.root.postDelayed({ finish() }, CLOSE_DELAY_MS)
            }
            ListeningState.Nothing -> showState(R.string.listening_nothing, retry = true)
            ListeningState.Error -> showState(R.string.listening_error, retry = true)
            ListeningState.NeedsMicrophone -> showState(R.string.listening_need_mic, retry = true)
            // Session terminée ailleurs (annulée, ou résultat déjà affiché) : l'écran n'a plus d'objet
            ListeningState.Idle -> if (sawSession) finish()
        }
    }

    private fun showHeard(text: String) {
        binding.heard.text = if (text.isEmpty()) "" else getString(R.string.listening_heard, text)
    }

    private fun stopPulse() {
        pulse?.cancel()
        binding.pulseRing.alpha = 1f
    }

    private fun showState(@StringRes title: Int, retry: Boolean) {
        binding.title.setText(title)
        binding.retry.visibility = if (retry) View.VISIBLE else View.GONE
        binding.hint.visibility = if (retry) View.GONE else View.VISIBLE
    }

    companion object {
        private const val PULSE_MS = 700L
        private const val PULSE_MIN_ALPHA = 0.35f
        private const val CLOSE_DELAY_MS = 1_200L

        fun open(context: Context) {
            context.startActivity(
                Intent(context, ListeningActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
