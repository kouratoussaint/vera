package com.fasosoft.vera.support

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.fasosoft.vera.BuildConfig
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.UpdateDecision
import com.fasosoft.vera.databinding.ActivityUpdateBinding
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.listening.VoiceKeys
import com.fasosoft.vera.ui.NavRail
import com.fasosoft.vera.ui.SystemScreens
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.themeColor
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Mise à jour par clé USB (F33) : choix de l'APK, vérification (Vera, même signature, plus
 * récente), puis installation confirmée par Android.
 */
class UpdateActivity : VeraActivity() {
    private lateinit var binding: ActivityUpdateBinding
    private var ready: File? = null

    private val pickApk = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { source -> verify { UsbUpdater.copy(this, source) } }
    }

    private val storagePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        showDetection()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUpdateBinding.inflate(layoutInflater)
        setContentView(binding.root)
        NavRail.bind(this, binding.rail, NavRail.Destination.SETTINGS)
        binding.installed.text = getString(R.string.update_installed, BuildConfig.VERSION_NAME)
        binding.choose.setOnClickListener { pickApk.launch(arrayOf("application/vnd.android.package-archive", "*/*")) }
        binding.install.setOnClickListener { install() }
        binding.detection.setOnClickListener { storagePermission.launch(Manifest.permission.READ_EXTERNAL_STORAGE) }
        showDetection()
        intent.getStringExtra(EXTRA_FILE)?.let { path -> verify { UsbUpdater.copy(File(path), this) } }
    }

    override fun onResume() {
        super.onResume()
        // Retour des réglages « Sources inconnues » : on peut maintenant installer
        if (ready != null) binding.install.isEnabled = true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (VoiceKeys.isVoiceKey(keyCode)) {
            ListeningActivity.open(this)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun verify(copy: () -> File?) {
        ready = null
        binding.install.visibility = View.GONE
        showResult(getString(R.string.update_checking), R.attr.veraTextSecondary)
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { copy()?.let { it to UsbUpdater.check(this@UpdateActivity, it) } }
            val decision = result?.second ?: UpdateDecision.Refuse(UpdateDecision.Reason.UNREADABLE, null)
            when (decision) {
                is UpdateDecision.Install -> {
                    ready = result?.first
                    showResult(
                        getString(R.string.update_ok, decision.candidate.versionName.orEmpty()),
                        R.attr.veraPositive,
                    )
                    binding.install.visibility = View.VISIBLE
                }
                is UpdateDecision.Refuse -> showResult(refusal(decision), R.attr.veraDanger)
            }
        }
    }

    private fun refusal(decision: UpdateDecision.Refuse): String = getString(
        when (decision.reason) {
            UpdateDecision.Reason.UNREADABLE -> R.string.update_unreadable
            UpdateDecision.Reason.OTHER_APP -> R.string.update_other_app
            UpdateDecision.Reason.UNSIGNED -> R.string.update_unsigned
            UpdateDecision.Reason.OTHER_SIGNATURE -> R.string.update_other_signature
            UpdateDecision.Reason.NOT_NEWER -> R.string.update_not_newer
        },
        decision.candidate?.versionName.orEmpty(),
    )

    private fun install() {
        val apk = ready ?: return
        if (!UsbUpdater.canInstall(this)) {
            showResult(getString(R.string.update_allow_install), R.attr.veraWarning)
            SystemScreens.open(
                this,
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:$packageName".toUri()),
            )
            return
        }
        binding.install.isEnabled = false
        lifecycleScope.launch(Dispatchers.IO) { UsbUpdater.install(this@UpdateActivity, apk) }
    }

    private fun showResult(text: String, color: Int) {
        binding.result.visibility = View.VISIBLE
        binding.result.text = text
        binding.result.setTextColor(themeColor(color))
    }

    /** Détection automatique des clés : seulement jusqu'à Android 9, avec la lecture du stockage. */
    private fun showDetection() {
        val possible = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
        val granted = possible &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        binding.detection.visibility = if (possible && !granted) View.VISIBLE else View.GONE
        binding.detectionStatus.setText(
            when {
                !possible -> R.string.update_detection_unavailable
                granted -> R.string.update_detection_on
                else -> R.string.update_detection_off
            },
        )
    }

    companion object {
        const val EXTRA_FILE = "file"
    }
}
