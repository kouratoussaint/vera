package com.fasosoft.vera.mobile

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import com.fasosoft.vera.mobile.databinding.ActivityScannerBinding
import com.fasosoft.vera.mobile.motion.Motion
import com.fasosoft.vera.mobile.motion.breathe
import com.fasosoft.vera.mobile.scanner.Scanner
import com.fasosoft.vera.mobile.scanner.ScannerFailure
import com.fasosoft.vera.mobile.scanner.ScannerState
import com.fasosoft.vera.mobile.scanner.ScannerStatus
import com.fasosoft.vera.mobile.screens.LinkTools
import com.fasosoft.vera.mobile.screens.ScannerLink
import com.fasosoft.vera.mobile.screens.ScannerLive
import com.fasosoft.vera.mobile.screens.ScannerRecords
import com.fasosoft.vera.mobile.screens.ScannerValues
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.sound.SoundPlayer
import com.fasosoft.vera.mobile.ui.GlowDrawable
import com.fasosoft.vera.mobile.ui.Icons
import com.fasosoft.vera.mobile.ui.PrimaryButton
import com.fasosoft.vera.mobile.ui.Toaster

/**
 * Boîtier OBD (Vera Mobile 0.9) : le téléphone se relie lui-même au boîtier ELM327, en Wi-Fi ou en
 * Bluetooth au choix, lit les valeurs de la voiture en direct (toutes celles qu'elle fournit depuis
 * 0.10), les codes défaut à la demande, et enregistre les relevés. S'ouvre depuis Moteur et clim,
 * Réglages › Pratique ou la notification.
 */
class ScannerActivity : VeraActivity() {
    private lateinit var binding: ActivityScannerBinding
    private lateinit var sounds: SoundPlayer
    private lateinit var toaster: Toaster
    private lateinit var link: ScannerLink
    private lateinit var live: ScannerLive
    private lateinit var records: ScannerRecords
    private lateinit var all: ScannerValues
    private val access = BluetoothAccess(this) {}
    private val bluetooth = BluetoothSwitch(this)
    private var unlisten: () -> Unit = {}
    private var shown: ScannerState? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityScannerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.background = GlowDrawable(this)
        sounds = SoundPlayer(this)
        toaster = Toaster(binding.toast.root, binding.toast.toastText)
        binding.back.setOnClickListener {
            sounds.play(Sound.TAP)
            finish()
        }
        link = ScannerLink(this, binding, LinkTools(access, bluetooth, sounds::play))
        link.changed = { render(Scanner.status) }
        Icons.lead(binding.allTitle, R.drawable.ic_vm_counters)
        Icons.lead(binding.codesTitle, R.drawable.ic_vm_injector)
        Icons.lead(binding.recordTitle, R.drawable.ic_vm_file_csv)
        live = ScannerLive(binding)
        records = ScannerRecords(this, binding, sounds::play) { toaster.show(it) }
        all = ScannerValues(this, binding, sounds::play) { toaster.show(it) }
        binding.readCodes.setOnClickListener {
            sounds.play(Sound.TAP)
            Scanner.readCodes()
        }
        binding.stateDot.breathe()
        bluetooth.watch { link.refresh() }
        if (savedInstanceState == null && Motion.enabled(this)) {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.vm_enter_right, R.anim.vm_stay)
        }
    }

    override fun onStart() {
        super.onStart()
        link.refresh()
        records.refresh()
        unlisten = Scanner.listen { render(it) }
    }

    override fun onStop() {
        unlisten()
        // Écran caché : plus besoin de faire défiler toute la liste, la cadence d'abord
        Scanner.browsing = false
        super.onStop()
    }

    override fun finish() {
        super.finish()
        if (Motion.enabled(this)) {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.vm_stay, R.anim.vm_leave_right)
        }
    }

    private fun render(status: ScannerStatus) {
        val (text, color) = when (status.state) {
            ScannerState.IDLE -> R.string.scanner_state_idle to R.color.vm_text_soft
            ScannerState.CONNECTING -> R.string.scanner_state_connecting to R.color.vm_accent
            ScannerState.WAITING_CAR -> R.string.scanner_state_waiting to R.color.vm_warning
            ScannerState.LIVE ->
                (if (status.wifi) R.string.scanner_state_live_wifi else R.string.scanner_state_live_bluetooth) to
                    R.color.vm_positive
        }
        binding.stateText.setText(text)
        binding.stateDot.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, color))
        button(status)
        failure(status.failure)
        link.collapse(status.state != ScannerState.IDLE)
        live.show(status)
        all.show(status)
        records.show(status)
        if (status.state != shown) changed(status)
        shown = status.state
        // Relié, l'écran reste allumé comme un tableau de bord
        if (status.connected) window.addFlags(KEEP_ON) else window.clearFlags(KEEP_ON)
    }

    private fun button(status: ScannerStatus) {
        val button = PrimaryButton(binding.connect)
        when (status.state) {
            ScannerState.IDLE -> {
                val icon = if (link.wifi) R.drawable.ic_vm_wifi else R.drawable.ic_vm_bluetooth
                button.idle(icon, R.string.scanner_connect) { connect() }
            }
            ScannerState.CONNECTING -> button.busy(R.string.scanner_connecting)
            else -> button.idle(R.drawable.ic_vm_close, R.string.scanner_disconnect) {
                sounds.play(Sound.TAP)
                Scanner.disconnect()
            }
        }
    }

    private fun failure(failure: ScannerFailure?) {
        binding.failure.visibility = if (failure == null) View.GONE else View.VISIBLE
        binding.failure.text = when (failure) {
            ScannerFailure.NO_WIFI -> getString(R.string.scanner_fail_no_wifi)
            ScannerFailure.UNREACHABLE -> getString(R.string.scanner_fail_unreachable)
            ScannerFailure.NO_DEVICE -> getString(R.string.scanner_fail_no_device)
            ScannerFailure.LOST -> getString(R.string.scanner_fail_lost)
            null -> null
        }
    }

    /** Un son quand la liaison change : réussite à l'arrivée des valeurs, erreur si elle échoue. */
    private fun changed(status: ScannerStatus) {
        when {
            shown == null -> Unit
            status.state == ScannerState.LIVE -> sounds.play(Sound.SUCCESS)
            status.failure != null -> sounds.play(Sound.ERROR)
        }
    }

    private fun connect() {
        sounds.play(Sound.TAP)
        val target = link.target() ?: return
        if (target.wifi) {
            Scanner.connect(this, target)
        } else {
            access.then { bluetooth.then({ Scanner.connect(this, target) }) {} }
        }
    }

    private companion object {
        const val KEEP_ON = android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
    }
}
