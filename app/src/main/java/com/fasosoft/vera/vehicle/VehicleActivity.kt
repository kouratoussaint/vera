package com.fasosoft.vera.vehicle

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.followup.Odometer
import com.fasosoft.vera.feature.obd.VehicleSheet
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.listening.VoiceKeys
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.dp
import com.fasosoft.vera.ui.expandTouch
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.ui.views.Glow
import com.fasosoft.vera.ui.views.GlowDrawable
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * « Mon véhicule », fiche (F15 à F17, F20), d'après la maquette AuroreVehicule : ce que l'OBD a
 * lu, avec sa provenance ; chaque ligne se corrige au toucher. Import d'une fiche par fichier.
 */
class VehicleActivity : VeraActivity() {
    private lateinit var screen: VehicleSheetScreen
    private lateinit var editor: SheetEditor
    private val importFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(::read) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_vehicle)
        editor = SheetEditor(this)
        val root = findViewById<View>(R.id.sheetRoot)
        val glow = themeColor(R.attr.veraGlow1)
        if (android.graphics.Color.alpha(glow) > 0) {
            root.background =
                GlowDrawable(
                    themeColor(R.attr.veraBackground),
                    listOf(Glow(GLOW_X, GLOW_Y, dp(GLOW_RX), dp(GLOW_RY), glow)),
                )
        }
        screen = VehicleSheetScreen(root, editor::edit)
        findViewById<View>(R.id.back).apply {
            setOnClickListener { finish() }
            expandTouch()
        }
        findViewById<View>(R.id.sheetDictate).setOnClickListener { ListeningActivity.open(this) }
        findViewById<View>(R.id.sheetImport).setOnClickListener {
            importFile.launch(arrayOf("application/json", "text/plain", "*/*"))
        }
        findViewById<View>(R.id.sheetValidate).setOnClickListener {
            startActivity(Intent(this, VehicleHealthActivity::class.java))
            finish()
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                merge(
                    VehicleState.vehicle.map { },
                    VeraState.obd.map { },
                    VeraState.followUp.snapshot.map { },
                    Garages.garage.map { },
                ).collect { render() }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (VoiceKeys.isVoiceKey(keyCode)) {
            ListeningActivity.open(this)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun render() {
        val obd = VeraState.obd.value
        screen.render(
            SheetUi(
                vehicleName = Garages.garage.value.vehicle.name,
                sheet = VehicleState.vehicle.value,
                odometer = VeraState.followUp.snapshot.value?.followUp?.odometer ?: Odometer(),
                obd = obd.status,
                reading = obd.readingVehicle,
                readSeconds = VehicleState.readSeconds,
                boxChosen = VeraPreferences(this).obdTarget != null,
            ),
        )
    }

    private fun read(uri: Uri) = lifecycleScope.launch {
        val sheet = withContext(Dispatchers.IO) {
            try {
                contentResolver.openInputStream(uri)?.use {
                    it.readBytes().decodeToString()
                }?.let(VehicleSheet::fromJson)
            } catch (_: IOException) {
                null
            }
        }
        sheet?.let(VehicleState::update)
        Toast.makeText(
            this@VehicleActivity,
            if (sheet != null) R.string.vehicle_imported else R.string.vehicle_file_error,
            Toast.LENGTH_LONG,
        ).show()
    }

    private companion object {
        const val GLOW_X = 0.24f
        const val GLOW_Y = 0.52f
        const val GLOW_RX = 520f
        const val GLOW_RY = 420f
    }
}
