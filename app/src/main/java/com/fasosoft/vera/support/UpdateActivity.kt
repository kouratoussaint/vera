package com.fasosoft.vera.support

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.fasosoft.vera.BuildConfig
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.UpdateDecision
import com.fasosoft.vera.databinding.ActivityUpdateBinding
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.SystemScreens
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.themeColor
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Mise à jour par clé USB (F33) ou, v0.46, par internet ([OnlineUpdatePanel]) : choix de l'APK,
 * vérification (Vera, même signature, plus récente), puis installation confirmée par Android.
 */
class UpdateActivity : VeraActivity() {
    private lateinit var binding: ActivityUpdateBinding
    private var ready: File? = null
    private lateinit var online: OnlineUpdatePanel

    private val pickApk = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { source -> verify { UsbUpdater.copy(this, source) } }
    }

    /** Vrai quand la lecture du stockage est demandée pour chercher l'APK faute de sélecteur. */
    private var searchAfterPermission = false

    private val storagePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        showDetection()
        if (searchAfterPermission) {
            searchAfterPermission = false
            if (granted) searchStorage() else showResult(getString(R.string.update_need_storage), R.attr.veraWarning)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUpdateBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.dock.bind(this, DockView.Destination.SETTINGS)
        binding.installed.text = getString(R.string.update_installed, BuildConfig.VERSION_NAME)
        // v0.45 : ce qu'apporte la version installée, en trois lignes, puis « Quoi de neuf »
        binding.news.text = NewsFile.current(this)
            ?.let { release ->
                (listOf(release.title) + release.items.take(NEWS_LINES).map { "•  $it" }).joinToString("\n")
            }
            .orEmpty()
        binding.whatsNew.setOnClickListener { startActivity(WhatsNewActivity.intent(this)) }
        // v0.46 : par internet, si le conducteur l'a autorisé ; même vérification que la clé
        online = OnlineUpdatePanel(this, binding) { file -> verify { file } }
        binding.choose.setOnClickListener { if (!pickApk.tryLaunch(APK_TYPES)) searchStorage() }
        binding.install.setOnClickListener { install() }
        binding.detection.setOnClickListener { storagePermission.launch(Manifest.permission.READ_EXTERNAL_STORAGE) }
        showDetection()
        intent.getStringExtra(EXTRA_FILE)?.let { path -> verify { UsbUpdater.copy(File(path), this) } }
    }

    override fun onResume() {
        super.onResume()
        // Retour des réglages « Sources inconnues » : on peut maintenant installer
        if (ready != null) binding.install.isEnabled = true
        online.render()
    }

    /** Pas de sélecteur de fichiers sur l'autoradio : Vera cherche elle-même sur les clés (v0.23). */
    private fun searchStorage() {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                showResult(getString(R.string.update_no_picker), R.attr.veraWarning)
            !canReadStorage(this) -> {
                searchAfterPermission = true
                storagePermission.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            else -> lifecycleScope.launch {
                showResult(getString(R.string.update_searching), R.attr.veraTextSecondary)
                offer(withContext(Dispatchers.IO) { apksOnStorage(this@UpdateActivity) })
            }
        }
    }

    private fun offer(found: List<File>) {
        when (found.size) {
            0 -> showResult(getString(R.string.update_none_found), R.attr.veraWarning)
            1 -> verify { UsbUpdater.copy(found.first(), this) }
            else -> AlertDialog.Builder(this)
                .setTitle(R.string.update_choose)
                .setItems(found.map(File::getName).toTypedArray()) { _, which ->
                    verify { UsbUpdater.copy(found[which], this) }
                }
                .show()
        }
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
        val granted = canReadStorage(this)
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
        private const val NEWS_LINES = 3
        const val EXTRA_FILE = "file"
        private val APK_TYPES = arrayOf("application/vnd.android.package-archive", "*/*")
    }
}
