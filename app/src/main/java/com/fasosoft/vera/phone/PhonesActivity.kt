package com.fasosoft.vera.phone

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.VeraSound
import com.fasosoft.vera.core.sync.ChangeStates
import com.fasosoft.vera.core.sync.PairingCode
import com.fasosoft.vera.core.sync.PairingFlow
import com.fasosoft.vera.core.sync.SyncFailure
import com.fasosoft.vera.core.sync.SyncProtocol
import com.fasosoft.vera.databinding.ActivityPhonesBinding
import com.fasosoft.vera.databinding.ItemPhoneBinding
import com.fasosoft.vera.databinding.ItemPhoneChangeBinding
import com.fasosoft.vera.feature.speed.Typing
import com.fasosoft.vera.service.VeraSounds
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.Motion
import com.fasosoft.vera.ui.QrCodes
import com.fasosoft.vera.ui.TopToast
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.expandTouch
import com.fasosoft.vera.ui.themeColor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * « Téléphones associés » (v0.67 lot M0 ; v0.69 d'après la maquette 11, protocole 2, ADR 0042) :
 * trois téléphones au plus, association à l'arrêt seulement, QR code de 2 minutes avec compte à
 * rebours, code à 6 chiffres confirmé par le conducteur avant d'enregistrer, « Retirer » confirmé.
 * « associe mon téléphone » à la voix ouvre l'écran avec le QR code déjà affiché.
 */
class PhonesActivity : VeraActivity() {
    private lateinit var binding: ActivityPhonesBinding
    private lateinit var panel: PhonesPanel
    private lateinit var toast: TopToast
    private lateinit var sounds: VeraSounds
    private var code: PairingCode? = null
    private var countdown: Job? = null
    private var moving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPhonesBinding.inflate(layoutInflater)
        setContentView(binding.root)
        panel = PhonesPanel(binding)
        toast = TopToast(binding.toast, binding.toastText)
        sounds = VeraSounds(this)
        binding.back.setOnClickListener { finish() }
        binding.back.expandTouch()
        binding.dock.bind(this, DockView.Destination.SETTINGS)
        binding.add.setOnClickListener { startPairing() }
        binding.cancel.setOnClickListener { stopPairing(null) }
        binding.visible.setOnClickListener { PhoneBluetooth.discoverable(this) }
        binding.newCode.setOnClickListener { startPairing() }
        binding.no.setOnClickListener { answer(false) }
        binding.yes.setOnClickListener { answer(true) }
        binding.finish.setOnClickListener { panel.show(PhonesMode.IDLE) }
        binding.keep.setOnClickListener { binding.scrim.visibility = View.GONE }
        PhonesBluetoothBar(this, binding)
        Motion.pressableTree(binding.root)
        moving = !Typing.allowed(VeraState.speed.value.speedKmh)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { VeraState.speed.collect { onSpeed(!Typing.allowed(it.speedKmh)) } }
                launch { PhonePairing.ask.collect { it?.let(::onAsk) } }
                launch { PhonePairing.ended.collect(::onEnd) }
                launch { PhoneChanges.updates.collect { renderReceived() } }
                // v0.80 : téléphone retiré à sa demande (« Oublier cette Vera »)
                launch {
                    PhoneForget.byPhone.collect { name ->
                        renderList()
                        toast.show(getString(R.string.phones_toast_forgotten, name))
                    }
                }
            }
        }
        renderList()
        if (intent.getBooleanExtra(EXTRA_PAIR, false)) startPairing()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_PAIR, false) && panel.mode != PhonesMode.QR) startPairing()
    }

    override fun onDestroy() {
        // Le QR code affiché ne sert plus une fois l'écran fermé
        if (isFinishing && panel.mode == PhonesMode.QR) code?.let { PairedPhones.remove(this, it.pairId) }
        sounds.release()
        super.onDestroy()
    }

    /** Liste des téléphones associés et bouton d'association (bloqué en roulant ou à trois). */
    private fun renderList() {
        val phones = PairedPhones.list(this)
        val paired = phones.filterNot { it.pending }
        binding.count.text = getString(R.string.phones_count, paired.size, SyncProtocol.MAX_PHONES)
        binding.none.visibility = if (paired.isEmpty()) View.VISIBLE else View.GONE
        binding.list.removeAllViews()
        val now = System.currentTimeMillis()
        paired.forEach { phone ->
            val row = ItemPhoneBinding.inflate(layoutInflater, binding.list, false)
            row.phoneName.text = phone.name
            row.phoneSub.text = PhoneBluetooth.subtitle(this, phone, now)
            row.phoneRemove.setOnClickListener { askRemove(phone) }
            Motion.pressable(row.phoneRemove)
            binding.list.addView(row.root)
        }
        val blocked = PairingRules.blocked(phones, moving)
        binding.add.setBackgroundResource(
            if (blocked ==
                null
            ) {
                R.drawable.bg_phone_pill
            } else {
                R.drawable.bg_phone_pill_blocked
            },
        )
        val color = themeColor(if (blocked == null) R.attr.veraOnAccent else R.attr.veraTextSecondary)
        binding.addLabel.setTextColor(color)
        binding.addIcon.imageTintList = ColorStateList.valueOf(color)
        binding.addIcon.setImageResource(if (blocked == null) R.drawable.ic_m_plus else R.drawable.ic_m_lock)
        binding.addLabel.setText(
            when (blocked) {
                SyncFailure.MOVING -> R.string.phones_blocked_moving
                SyncFailure.FULL -> R.string.phones_blocked_full
                else -> R.string.phones_pair
            },
        )
    }

    /** v0.71 : « Reçu des téléphones » : les trois derniers changements, appliqués, en attente ou refusés. */
    private fun renderReceived() {
        val entries = PhoneChanges.recent(this, RECEIVED_ROWS)
        binding.receivedNone.visibility = if (entries.isEmpty()) View.VISIBLE else View.GONE
        binding.received.removeAllViews()
        entries.forEach { entry ->
            val row = ItemPhoneChangeBinding.inflate(layoutInflater, binding.received, false)
            val (icon, color) = when (entry.state) {
                ChangeStates.APPLIED -> R.drawable.ic_m_check to R.attr.veraPositive
                ChangeStates.QUEUED -> R.drawable.ic_m_clock to R.attr.veraWarning
                else -> R.drawable.ic_m_alert to R.attr.veraDanger
            }
            row.changeIcon.setImageResource(icon)
            row.changeIcon.imageTintList = ColorStateList.valueOf(themeColor(color))
            row.changeText.text = ChangeText.label(this, entry)
            row.changeState.text = ChangeText.state(this, entry)
            binding.received.addView(row.root)
        }
    }

    /** Nouveau QR code, valable 2 minutes ; le précédent ne sert plus. */
    private fun startPairing() {
        if (PairingRules.blocked(PairedPhones.list(this), moving) != null) {
            sounds.play(VeraSound.PAIRING_REFUSED, duckMusic = false)
            return
        }
        val shown = PhoneBluetooth.code(this) ?: return
        PairedPhones.create(this, shown)
        PhoneServer.start(this)
        code = shown
        binding.qr.setImageBitmap(QrCodes.bitmap(shown.text()))
        binding.visible.visibility = if (shown.address == null) View.VISIBLE else View.GONE
        DiagnosticLog.info(Area.TELEPHONE, "Téléphone : QR code d'association affiché (2 min)")
        panel.show(PhonesMode.QR)
        countdown?.cancel()
        countdown = lifecycleScope.launch {
            while (panel.mode == PhonesMode.QR) {
                val remaining = PairingRules.remaining(shown.expiresAt ?: 0, System.currentTimeMillis() / MILLIS)
                panel.countdown(remaining)
                if (remaining == 0L) {
                    PairedPhones.remove(this@PhonesActivity, shown.pairId)
                    panel.show(PhonesMode.EXPIRED)
                    sounds.play(VeraSound.PAIRING_REFUSED, duckMusic = false)
                } else {
                    delay(TICK_MS)
                }
            }
        }
    }

    /** « Annuler », ou la voiture se met à rouler : le QR code affiché ne sert plus. */
    private fun stopPairing(message: Int?) {
        countdown?.cancel()
        code?.let { PairedPhones.remove(this, it.pairId) }
        code = null
        if (!PairedPhones.any(this)) PhoneServer.stop()
        panel.show(PhonesMode.IDLE)
        message?.let { toast.show(getString(it)) }
    }

    private fun onSpeed(now: Boolean) {
        if (now == moving) return
        moving = now
        renderList()
        if (!now) return
        when (panel.mode) {
            PhonesMode.QR -> stopPairing(R.string.phones_toast_moving).also {
                sounds.play(VeraSound.PAIRING_REFUSED, duckMusic = false)
            }
            PhonesMode.CONFIRM, PhonesMode.PAIRING -> PhonePairing.cancel(PairingFlow.MOVING)
            else -> Unit
        }
    }

    /** Un téléphone a scanné le QR code : le même code à 6 chiffres doit s'y afficher. */
    private fun onAsk(ask: PairingAsk) {
        countdown?.cancel()
        panel.confirm(ask)
        panel.show(PhonesMode.CONFIRM)
        sounds.play(VeraSound.SHEET, duckMusic = false)
    }

    private fun answer(yes: Boolean) {
        PhonePairing.answer(yes)
        panel.show(if (yes) PhonesMode.PAIRING else PhonesMode.IDLE)
    }

    private fun onEnd(end: PairingEnd) {
        code = null
        renderList()
        when (end) {
            is PairingEnd.Paired -> {
                panel.done(end.phoneName)
                panel.show(PhonesMode.DONE)
                sounds.play(VeraSound.PAIRED, duckMusic = false)
                toast.show(getString(R.string.phones_toast_paired, end.phoneName))
            }
            is PairingEnd.Refused -> {
                panel.show(PhonesMode.IDLE)
                sounds.play(VeraSound.PAIRING_REFUSED, duckMusic = false)
                toast.show(getString(refusal(end.reason)))
            }
        }
    }

    /** « Retirer » demande confirmation ; puis le secret est effacé et la liaison coupée. */
    private fun askRemove(phone: PairedPhone) {
        binding.removeTitle.text = getString(R.string.phones_remove_title, phone.name)
        binding.scrim.visibility = View.VISIBLE
        sounds.play(VeraSound.SHEET, duckMusic = false)
        binding.removeConfirm.setOnClickListener {
            binding.scrim.visibility = View.GONE
            // v0.80 : ses changements en attente sont aussi abandonnés
            PhoneForget.remove(this, phone.pairId)
            PhoneLinks.drop(phone.pairId)
            DiagnosticLog.info(Area.TELEPHONE, "Téléphone : association retirée par le conducteur")
            renderList()
            toast.show(getString(R.string.phones_toast_removed, phone.name))
        }
    }

    companion object {
        /** v0.69 : « associe mon téléphone » à la voix : QR code affiché dès l'ouverture. */
        const val EXTRA_PAIR = "com.fasosoft.vera.ASSOCIER"
        private const val TICK_MS = 1_000L
        private const val RECEIVED_ROWS = 3
        private const val MILLIS = 1_000L

        private fun refusal(reason: String) = when (reason) {
            PairingFlow.MOVING -> R.string.phones_toast_moving
            PairingFlow.DECLINED -> R.string.phones_toast_declined
            PairingFlow.WRONG_CODE -> R.string.phones_toast_code
            else -> R.string.phones_toast_stopped
        }
    }
}
