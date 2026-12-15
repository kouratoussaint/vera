package com.fasosoft.vera.mobile

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.lifecycleScope
import com.fasosoft.vera.core.sync.PairingCode
import com.fasosoft.vera.mobile.databinding.ActivityPairingBinding
import com.fasosoft.vera.mobile.navigation.ExitGuard
import com.fasosoft.vera.mobile.pairing.OpenLink
import com.fasosoft.vera.mobile.pairing.Page
import com.fasosoft.vera.mobile.pairing.PairingPages
import com.fasosoft.vera.mobile.pairing.PairingSession
import com.fasosoft.vera.mobile.pairing.Problem
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.sound.SoundPlayer
import com.fasosoft.vera.mobile.ui.GlowDrawable
import com.fasosoft.vera.mobile.ui.Toaster
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import java.security.GeneralSecurityException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Associer Vera (lot M0b, protocole 2) : page « Associe ta Vera » (maquette Main), lecture du QR
 * code, refus d'un code expiré, liaison, code à 6 chiffres à comparer avec l'autoradio, réponse du
 * conducteur sur Vera, puis « Vera associée » ou « Association impossible » (maquette MobileEchec).
 * Le secret n'est enregistré qu'une fois l'association acceptée par Vera.
 */
class PairingActivity : VeraActivity() {
    private lateinit var binding: ActivityPairingBinding
    private lateinit var pages: PairingPages
    private lateinit var sounds: SoundPlayer
    private lateinit var toaster: Toaster
    private val exit = ExitGuard { SystemClock.elapsedRealtime() }
    private val access = BluetoothAccess(this) { fail(Problem.BLUETOOTH_OFF) }
    private val bluetooth = BluetoothSwitch(this)
    private val scanner = registerForActivityResult(ScanContract()) { result ->
        val text = result.contents
        if (text == null) pages.pair(::scan) else onScanned(text)
    }
    private var open: OpenLink? = null
    private val watchdog = Runnable { open?.abort() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPairingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.background = GlowDrawable(this)
        sounds = SoundPlayer(this)
        toaster = Toaster(binding.toast.root, binding.toast.toastText)
        pages = PairingPages(binding.page, sounds, toaster)
        pages.pair(::scan)
        if (savedInstanceState == null && intent.hasExtra(EXTRA_FORGOTTEN)) {
            val removed = intent.getBooleanExtra(EXTRA_FORGOTTEN, false)
            toaster.show(getString(if (removed) R.string.forget_done_vera else R.string.forget_done_phone))
        }
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = back()
            },
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        binding.root.removeCallbacks(watchdog)
        open?.abort()
    }

    /**
     * Retour : du code à 6 chiffres ou de l'échec, revient à « Associe ta Vera » (la liaison en cours
     * est fermée poliment) ; sur cette page, un premier appui avertit, le second dans les 2 s quitte.
     */
    private fun back() {
        val link = open
        when {
            link != null -> decline(link, problem = null)
            pages.page == Page.CODE || pages.page == Page.FAIL -> pages.pair(::scan)
            pages.page == Page.DONE -> Unit
            exit.press() -> finish()
            else -> toaster.show(getString(R.string.back_again))
        }
    }

    private fun scan() {
        exit.reset()
        sounds.play(Sound.TAP)
        val options = ScanOptions()
            .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            .setPrompt(getString(R.string.scan_prompt))
            .setBeepEnabled(false)
            .setOrientationLocked(false)
        // Bluetooth désactivé (0.8) : Android propose de l'activer avant le QR code
        access.then { bluetooth.then({ scanner.launch(options) }) { fail(Problem.BLUETOOTH_OFF) } }
    }

    private fun onScanned(text: String) {
        val code = PairingCode.parse(text)
        val problem = Problem.beforeLink(code, System.currentTimeMillis() / MILLIS)
        if (problem != null || code == null) {
            fail(problem ?: Problem.WRONG_QR)
            return
        }
        pages.connecting()
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { PairingSession(this@PairingActivity).open(code) } }
            result.onSuccess { linked(code, it) }.onFailure { fail(Problem.of(it)) }
        }
    }

    /** Vera répond. Pendant une association, elle attend qu'on compare les codes. */
    private fun linked(code: PairingCode, link: OpenLink) {
        if (!link.welcome.pairing) {
            // Déjà associé (même QR code lu deux fois) : rien à confirmer
            link.close()
            paired(code)
            return
        }
        open = link
        binding.root.postDelayed(watchdog, WATCHDOG_MS)
        pages.code(
            link.link.confirmCode,
            same = { confirm(code, link) },
            different = { decline(link, Problem.MISMATCH) },
        )
    }

    private fun confirm(code: PairingCode, link: OpenLink) {
        sounds.play(Sound.TAP)
        pages.waiting()
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { PairingSession(this@PairingActivity).confirm(link) }
            }
            done()
            result.onSuccess { paired(code) }.onFailure { fail(Problem.of(it)) }
        }
    }

    /** « Non » ou retour : fin polie de la liaison, Vera abandonne l'association. */
    private fun decline(link: OpenLink, problem: Problem?) {
        done()
        lifecycleScope.launch(Dispatchers.IO) { runCatching { link.close() } }
        if (problem != null) fail(problem) else pages.pair(::scan)
    }

    private fun done() {
        binding.root.removeCallbacks(watchdog)
        open = null
    }

    private fun paired(code: PairingCode) {
        try {
            PairingStore.save(this, code)
        } catch (_: GeneralSecurityException) {
            fail(Problem.LOST)
            return
        }
        pages.paired {
            startActivity(Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_PAIRED, true))
            finish()
        }
    }

    private fun fail(problem: Problem) {
        done()
        pages.failed(problem, rescan = ::scan, later = { pages.pair(::scan) })
    }

    companion object {
        private const val MILLIS = 1000L

        /** Vera attend le conducteur 2 minutes au plus ; au-delà, une liaison muette est coupée. */
        private const val WATCHDOG_MS = 150_000L

        /** 0.17 : venue de « Oublier cette Vera » ; vrai si Vera a retiré ce téléphone. */
        const val EXTRA_FORGOTTEN = "oubliee"
    }
}
