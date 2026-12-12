package com.fasosoft.vera.mobile

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.fasosoft.vera.core.sync.LinkStats
import com.fasosoft.vera.core.sync.PairingCode
import com.fasosoft.vera.mobile.databinding.ActivityLinkTestBinding
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Vera Mobile, lot M0 « Liaison » (ADR 0041) : associer le téléphone à Vera avec le QR code, puis
 * essayer la liaison une fois ou vingt fois de suite, en surveillant la musique et les appels.
 */
class LinkTestActivity : ComponentActivity() {
    private lateinit var binding: ActivityLinkTestBinding
    private var busy = false
    private var lastText: String? = null
    private var pendingAction: (() -> Unit)? = null

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val action = pendingAction
        pendingAction = null
        if (missing().isEmpty()) action?.invoke() else binding.summary.setText(R.string.permissions_needed)
    }

    private val scanner = registerForActivityResult(ScanContract()) { result ->
        result.contents?.let(::onScanned)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLinkTestBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.version.text = getString(R.string.version, BuildConfig.VERSION_NAME)
        binding.pair.setOnClickListener { withBluetooth(::scan) }
        binding.testOnce.setOnClickListener { withBluetooth { testOnce(pairing = false) } }
        binding.testTwenty.setOnClickListener { withBluetooth(::testTwenty) }
        binding.share.setOnClickListener { share() }
        binding.forget.setOnClickListener { forget() }
        render()
    }

    private fun render() {
        val code = PairingStore.load(this)
        binding.status.text = code?.let { getString(R.string.status_paired, it.veraName) }
            ?: getString(R.string.status_none)
        binding.detail.text = when {
            code == null -> getString(R.string.status_none_detail)
            code.address != null -> getString(R.string.status_paired_detail, code.address)
            code.bluetoothName != null -> getString(
                R.string.status_paired_detail,
                getString(R.string.status_by_name, code.bluetoothName),
            )
            else -> getString(R.string.status_paired_detail, getString(R.string.status_unknown))
        }
        listOf(binding.testOnce, binding.testTwenty, binding.forget).forEach {
            it.visibility = if (code != null) View.VISIBLE else View.GONE
            it.isEnabled = !busy
        }
        binding.pair.isEnabled = !busy
        binding.share.visibility = if (lastText != null) View.VISIBLE else View.GONE
    }

    /** Bluetooth (« Appareils à proximité ») d'abord, puis l'action. */
    private fun withBluetooth(action: () -> Unit) {
        val needed = missing()
        if (needed.isEmpty()) {
            action()
        } else {
            pendingAction = action
            permissions.launch(needed.toTypedArray())
        }
    }

    private fun missing(): List<String> {
        val wanted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            listOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        return wanted.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
    }

    private fun scan() = scanner.launch(
        ScanOptions()
            .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            .setPrompt(getString(R.string.scan_prompt))
            .setBeepEnabled(false)
            .setOrientationLocked(false),
    )

    private fun onScanned(text: String) {
        val code = PairingCode.parse(text)
        if (code == null) {
            binding.summary.setText(R.string.scan_wrong)
            return
        }
        PairingStore.save(this, code)
        render()
        testOnce(pairing = true)
    }

    /** Une liaison ; à l'association, c'est elle qui fait connaître le téléphone à Vera. */
    private fun testOnce(pairing: Boolean) {
        val code = PairingStore.load(this) ?: return
        busy = true
        binding.summary.setText(R.string.running_once)
        binding.attempts.text = ""
        render()
        lifecycleScope.launch {
            val (attempt, welcome) = withContext(Dispatchers.IO) { LinkBench(this@LinkTestActivity, code).attempt() }
            busy = false
            lastText = ResultTexts.once(this@LinkTestActivity, attempt, welcome)
            binding.summary.text = when {
                pairing && attempt.ok -> getString(R.string.pair_done) + "\n" + lastText
                pairing -> getString(R.string.pair_failed, attempt.failure)
                else -> lastText
            }
            render()
        }
    }

    private fun testTwenty() {
        val code = PairingStore.load(this) ?: return
        busy = true
        render()
        val audio = AudioWatch(this).also { it.start() }
        lifecycleScope.launch {
            val attempts = withContext(Dispatchers.IO) {
                LinkBench(this@LinkTestActivity, code).run(LinkStats.TARGET, audio) { done ->
                    runOnUiThread {
                        binding.summary.text = getString(R.string.running_twenty, done.size, LinkStats.TARGET)
                        binding.attempts.text = ResultTexts.attempts(this@LinkTestActivity, done)
                    }
                }
            }
            busy = false
            val ok = LinkStats.succeeded(attempts)
            val verdict = if (ok == LinkStats.TARGET) {
                getString(R.string.twenty_verdict_ok)
            } else {
                getString(R.string.twenty_verdict_ko, ok)
            }
            val summary = listOf(verdict, LinkStats.summary(attempts), audio.stop()).joinToString("\n")
            binding.summary.text = summary
            lastText = summary + "\n\n" + ResultTexts.attempts(this@LinkTestActivity, attempts)
            render()
        }
    }

    private fun share() {
        val text = lastText ?: return
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.share_subject))
            .putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, getString(R.string.action_share)))
    }

    private fun forget() {
        AlertDialog.Builder(this)
            .setTitle(R.string.forget_title)
            .setMessage(R.string.forget_text)
            .setPositiveButton(R.string.forget) { _, _ ->
                PairingStore.forget(this)
                lastText = null
                binding.summary.text = ""
                binding.attempts.text = ""
                render()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
