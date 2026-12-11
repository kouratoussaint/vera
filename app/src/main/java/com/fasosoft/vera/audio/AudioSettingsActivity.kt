package com.fasosoft.vera.audio

import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.LinearLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.core.voice.AudioChannel
import com.fasosoft.vera.core.voice.VoiceStatus
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivityAudioSettingsBinding
import com.fasosoft.vera.databinding.ItemAudioChannelBinding
import com.fasosoft.vera.feature.assistant.wake.WakeSensitivity
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.service.label
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.SystemScreens
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.stateColor
import kotlinx.coroutines.launch

/**
 * « Son de Vera » : choix du canal audio de la voix, test, volume, moteur vocal et sensibilité du
 * mot de réveil.
 *
 * Sert à trouver le canal que l'autoradio fait vraiment entendre.
 */
class AudioSettingsActivity : VeraActivity() {
    private lateinit var binding: ActivityAudioSettingsBinding
    private lateinit var audio: AudioManager
    private val cards = mutableMapOf<AudioChannel, ItemAudioChannelBinding>()
    private lateinit var wake: WakeWordSwitch

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAudioSettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        audio = getSystemService(AudioManager::class.java)
        binding.dock.bind(this, DockView.Destination.SETTINGS)

        AudioChannel.entries.forEach { channel -> cards[channel] = createCard(channel) }
        binding.test.setOnClickListener { VeraService.testVoice(this) }
        binding.volumeDown.setOnClickListener { changeVolume(AudioManager.ADJUST_LOWER) }
        binding.volumeUp.setOnClickListener { changeVolume(AudioManager.ADJUST_RAISE) }
        sensitivityButtons().forEach { (level, button) ->
            button.setOnClickListener { VeraState.updateWakeSensitivity(level) }
        }
        binding.ttsSettings.setOnClickListener { SystemScreens.open(this, Intent(SystemScreens.TTS_SETTINGS)) }
        wake = WakeWordSwitch(this, binding.wakeWord, binding.wakeStatus)
        VoiceTuningPanel(this, binding).observe(this)
        // v0.39 : annonce des appels entrants
        binding.announceCalls.isActivated = VeraPreferences(this).announceCalls
        binding.announceCalls.setOnClickListener { button ->
            button.isActivated = !button.isActivated
            VeraPreferences(this).announceCalls = button.isActivated
        }
        // v0.54 : changements de la clim annoncés, désactivé par défaut
        binding.announceAir.isActivated = VeraPreferences(this).announceAir
        binding.announceAir.setOnClickListener { button ->
            button.isActivated = !button.isActivated
            VeraPreferences(this).announceAir = button.isActivated
        }
        // v0.42 (essai) : « stop » pendant que Vera parle
        binding.voiceInterrupt.isActivated = VeraPreferences(this).voiceInterrupt
        binding.voiceInterrupt.setOnClickListener { button ->
            button.isActivated = !button.isActivated
            VeraPreferences(this).voiceInterrupt = button.isActivated
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { VeraState.audioChannel.collect(::showChannel) }
                launch { VeraState.voiceEngine.collect(::showEngine) }
                launch { VeraState.voice.collect(::showVoiceStatus) }
                launch { VeraState.wakeWordActive.collect(wake::show) }
                launch {
                    VeraState.wakeSensitivity.collect { current ->
                        sensitivityButtons().forEach { (level, button) -> button.isActivated = level == current }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        showVolume()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        // Les boutons de volume de l'appareil peuvent changer un autre canal : on rafraîchit l'affichage
        binding.volume.post { showVolume() }
        return super.onKeyDown(keyCode, event)
    }

    private fun createCard(channel: AudioChannel): ItemAudioChannelBinding {
        val card = ItemAudioChannelBinding.inflate(layoutInflater, binding.channels, false)
        (card.root.layoutParams as LinearLayout.LayoutParams).topMargin =
            resources.getDimensionPixelSize(R.dimen.card_gap)
        val (name, description) = texts(channel)
        card.name.setText(name)
        card.description.setText(description)
        card.root.setOnClickListener {
            VeraState.updateAudioChannel(channel)
            VeraService.testVoice(this)
        }
        binding.channels.addView(card.root)
        return card
    }

    private fun showChannel(channel: AudioChannel) {
        cards.forEach { (each, card) -> card.root.isActivated = each == channel }
        showVolume()
    }

    private fun changeVolume(direction: Int) {
        audio.adjustStreamVolume(VeraState.audioChannel.value.stream, direction, AudioManager.FLAG_SHOW_UI)
        showVolume()
    }

    private fun showVolume() {
        val stream = VeraState.audioChannel.value.stream
        val volume = audio.getStreamVolume(stream)
        binding.volume.text = getString(R.string.audio_volume_value, volume, audio.getStreamMaxVolume(stream))
        binding.volumeZero.visibility = if (volume == 0) View.VISIBLE else View.GONE
        binding.volumeZero.stateColor(R.attr.veraWarning)
    }

    private fun showEngine(packageName: String?) {
        binding.engine.text = when (packageName) {
            null -> getString(R.string.audio_engine_unknown)
            else -> try {
                val info = packageManager.getApplicationInfo(packageName, 0)
                "${packageManager.getApplicationLabel(info)} ($packageName)"
            } catch (_: PackageManager.NameNotFoundException) {
                packageName
            }
        }
    }

    private fun showVoiceStatus(status: VoiceStatus) {
        binding.voiceStatus.setText(status.label())
        val color = if (status == VoiceStatus.READY) R.attr.veraPositive else R.attr.veraWarning
        binding.voiceStatus.stateColor(color)
    }

    private fun sensitivityButtons() = listOf(
        WakeSensitivity.LOW to binding.sensitivityLow,
        WakeSensitivity.NORMAL to binding.sensitivityNormal,
        WakeSensitivity.HIGH to binding.sensitivityHigh,
    )

    private fun texts(channel: AudioChannel): Pair<Int, Int> = when (channel) {
        AudioChannel.NAVIGATION -> R.string.audio_channel_navigation to R.string.audio_channel_navigation_desc
        AudioChannel.MEDIA -> R.string.audio_channel_media to R.string.audio_channel_media_desc
        AudioChannel.ALARM -> R.string.audio_channel_alarm to R.string.audio_channel_alarm_desc
        AudioChannel.NOTIFICATION -> R.string.audio_channel_notification to R.string.audio_channel_notification_desc
        AudioChannel.CALL -> R.string.audio_channel_call to R.string.audio_channel_call_desc
    }
}
