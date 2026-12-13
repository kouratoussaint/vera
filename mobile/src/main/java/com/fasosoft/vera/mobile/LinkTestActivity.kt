package com.fasosoft.vera.mobile

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.fasosoft.vera.core.sync.LinkStats
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.databinding.ActivityLinkTestBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Vera Mobile, lot M0 « Liaison » (ADR 0041) : avec la Vera associée, essayer la liaison une fois ou
 * vingt fois de suite, en surveillant la musique et les appels. L'association se fait depuis
 * l'accueil de l'appli ([PairingActivity]), plus ici.
 */
class LinkTestActivity : ComponentActivity() {
    private lateinit var binding: ActivityLinkTestBinding
    private var busy = false
    private var lastText: String? = null
    private val access = BluetoothAccess(this) { binding.summary.setText(R.string.permissions_needed) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLinkTestBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.version.text = getString(R.string.version, BuildConfig.VERSION_NAME)
        binding.pair.visibility = View.GONE
        binding.testOnce.setOnClickListener { access.then(::testOnce) }
        binding.testTwenty.setOnClickListener { access.then(::testTwenty) }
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
        binding.share.visibility = if (lastText != null) View.VISIBLE else View.GONE
    }

    /** Une liaison, avec les mesures. */
    private fun testOnce() {
        val code = PairingStore.load(this) ?: return
        busy = true
        binding.summary.setText(R.string.running_once)
        binding.attempts.text = ""
        render()
        lifecycleScope.launch {
            val (attempt, welcome) = withContext(Dispatchers.IO) { LinkBench(this@LinkTestActivity, code).attempt() }
            busy = false
            lastText = ResultTexts.once(this@LinkTestActivity, attempt, welcome)
            binding.summary.text = lastText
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
                CopyStore.clear(this)
                com.fasosoft.vera.mobile.changes.ChangeQueue.clear(this)
                com.fasosoft.vera.mobile.backup.BackupStore.clear(this)
                startActivity(
                    Intent(this, PairingActivity::class.java).addFlags(
                        Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK,
                    ),
                )
                finish()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
