package io.github.kouratoussaint.vera

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.kouratoussaint.vera.core.voice.VoiceStatus
import io.github.kouratoussaint.vera.data.VeraPreferences
import io.github.kouratoussaint.vera.databinding.ActivityMainBinding
import io.github.kouratoussaint.vera.feature.greeting.GreetingBuilder
import io.github.kouratoussaint.vera.feature.greeting.GreetingPhrases
import io.github.kouratoussaint.vera.service.VeraService
import io.github.kouratoussaint.vera.service.VeraState
import io.github.kouratoussaint.vera.service.label
import java.time.LocalDateTime
import kotlinx.coroutines.launch

/** Écran d'accueil de la v0.1 : salutation, heure, état de la voix et prénom. */
class MainActivity : ComponentActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var preferences: VeraPreferences
    private val greetings by lazy { GreetingBuilder(GreetingPhrases.loadFrench()) }

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        preferences = VeraPreferences(this)

        binding.firstName.setText(preferences.firstName)
        binding.saveFirstName.setOnClickListener { saveFirstName() }
        binding.greetNow.setOnClickListener { VeraService.start(this, greetNow = true) }
        binding.version.text = getString(R.string.version_label, BuildConfig.VERSION_NAME)

        askNotificationPermission()
        VeraService.start(this)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                VeraState.voice.collect(::showVoiceStatus)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshHeader()
    }

    private fun refreshHeader() {
        val now = LocalDateTime.now()
        binding.greetingTitle.text = greetings.title(preferences.firstName, now)
        binding.dateLine.text = greetings.dateWords(now.toLocalDate()).replaceFirstChar(Char::titlecase)
    }

    private fun saveFirstName() {
        preferences.firstName = binding.firstName.text.toString()
        refreshHeader()
        Toast.makeText(this, R.string.first_name_saved, Toast.LENGTH_SHORT).show()
    }

    private fun showVoiceStatus(status: VoiceStatus) {
        binding.voiceStatus.setText(status.label())
        val color = if (status == VoiceStatus.READY) R.color.vera_cyan else R.color.vera_amber
        binding.voiceStatus.setTextColor(ContextCompat.getColor(this, color))
        when (status) {
            VoiceStatus.MISSING_FRENCH_VOICE -> {
                binding.voiceAction.setText(R.string.voice_install)
                binding.voiceAction.setOnClickListener { open(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }
            }
            else -> {
                binding.voiceAction.setText(R.string.voice_settings)
                binding.voiceAction.setOnClickListener { open(Intent(TTS_SETTINGS)) }
            }
        }
    }

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private companion object {
        const val TTS_SETTINGS = "com.android.settings.TTS_SETTINGS"
    }
}
