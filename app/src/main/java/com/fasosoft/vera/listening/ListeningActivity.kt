package com.fasosoft.vera.listening

import android.Manifest
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.fasosoft.vera.R
import com.fasosoft.vera.core.voice.SpeechInput
import com.fasosoft.vera.databinding.ActivityListeningBinding
import com.fasosoft.vera.service.VeraService

/**
 * Écran « Vera écoute » (F04 à F06) : ouvert par le bouton « Parler à Vera », par la commande au volant
 * ou par le bouton d'assistant de l'appareil. Écoute une phrase, l'envoie au service qui répond, puis se ferme.
 */
class ListeningActivity :
    ComponentActivity(),
    SpeechInput.Listener {
    private lateinit var binding: ActivityListeningBinding
    private lateinit var audio: AudioManager
    private var pulse: ObjectAnimator? = null
    private var listening = false

    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        .build()

    private val microphonePermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) start() else showMicrophoneNeeded()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityListeningBinding.inflate(layoutInflater)
        setContentView(binding.root)
        audio = getSystemService(AudioManager::class.java)
        binding.cancel.setOnClickListener { finish() }
        binding.retry.setOnClickListener { start() }
        pulse = ObjectAnimator.ofFloat(binding.pulseRing, View.ALPHA, PULSE_MIN_ALPHA, 1f).apply {
            duration = PULSE_MS
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
        }
    }

    override fun onStart() {
        super.onStart()
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) start() else microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    override fun onStop() {
        stopListening()
        super.onStop()
    }

    private fun start() {
        VeraService.stopSpeaking(this)
        showState(R.string.listening_preparing, retry = false)
        binding.heard.text = ""
        VoiceRecognition.get(this).prepare { ready ->
            if (!ready) {
                onError()
            } else if (!isFinishing) {
                listening = true
                audio.requestAudioFocus(focusRequest)
                beep()
                showState(R.string.listening_title, retry = false)
                pulse?.start()
                VoiceRecognition.get(this).listen(VoiceRecognition.grammar, this)
            }
        }
    }

    private fun stopListening() {
        if (listening) VoiceRecognition.get(this).cancel()
        listening = false
        pulse?.cancel()
        binding.pulseRing.alpha = 1f
        audio.abandonAudioFocusRequest(focusRequest)
    }

    override fun onPartial(text: String) {
        binding.heard.text = getString(R.string.listening_heard, text)
    }

    override fun onResult(text: String) {
        stopListening()
        binding.heard.text = getString(R.string.listening_heard, text)
        VeraService.handleCommand(this, text)
        binding.root.postDelayed({ finish() }, CLOSE_DELAY_MS)
    }

    override fun onSilence() {
        stopListening()
        showState(R.string.listening_nothing, retry = true)
    }

    override fun onError() {
        stopListening()
        showState(R.string.listening_error, retry = true)
    }

    private fun showMicrophoneNeeded() {
        showState(R.string.listening_need_mic, retry = true)
        binding.retry.setText(R.string.listening_allow_mic)
        binding.retry.setOnClickListener { microphonePermission.launch(Manifest.permission.RECORD_AUDIO) }
    }

    private fun showState(@StringRes title: Int, retry: Boolean) {
        binding.title.setText(title)
        binding.retry.visibility = if (retry) View.VISIBLE else View.GONE
        binding.hint.visibility = if (retry) View.GONE else View.VISIBLE
    }

    private fun beep() {
        val tone = ToneGenerator(AudioManager.STREAM_MUSIC, BEEP_VOLUME)
        tone.startTone(ToneGenerator.TONE_PROP_BEEP, BEEP_MS)
        binding.root.postDelayed({ tone.release() }, BEEP_MS.toLong() * 2)
    }

    companion object {
        private const val PULSE_MS = 700L
        private const val PULSE_MIN_ALPHA = 0.35f
        private const val CLOSE_DELAY_MS = 1_200L
        private const val BEEP_VOLUME = 60
        private const val BEEP_MS = 120

        fun open(context: Context) {
            context.startActivity(
                Intent(context, ListeningActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
