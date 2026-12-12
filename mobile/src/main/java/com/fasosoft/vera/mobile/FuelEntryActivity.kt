package com.fasosoft.vera.mobile

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import com.fasosoft.vera.core.sync.ChangeKinds
import com.fasosoft.vera.core.sync.FuelEntryChange
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.changes.Changes
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.Words
import com.fasosoft.vera.mobile.databinding.ActivityFormBinding
import com.fasosoft.vera.mobile.databinding.ViewNoteBinding
import com.fasosoft.vera.mobile.motion.Motion
import com.fasosoft.vera.mobile.screens.Setting
import com.fasosoft.vera.mobile.screens.SettingRows
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.sound.SoundPlayer
import com.fasosoft.vera.mobile.ui.Field
import com.fasosoft.vera.mobile.ui.GlowDrawable
import com.fasosoft.vera.mobile.ui.Haptics
import com.fasosoft.vera.mobile.ui.PrimaryButton
import java.time.LocalDate

/**
 * Ajouter un plein (maquette MobilePlein, lot M2) : litres, montant, kilométrage, plein complet. Le
 * plein part dans la file des changements : envoyé à Vera à la prochaine liaison, ajouté au carnet
 * quand la voiture est à l'arrêt (protocole 4).
 */
class FuelEntryActivity : ComponentActivity() {
    private lateinit var binding: ActivityFormBinding
    private lateinit var sounds: SoundPlayer
    private lateinit var liters: Field
    private lateinit var amount: Field
    private lateinit var km: Field
    private var full = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFormBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.background = GlowDrawable(this)
        sounds = SoundPlayer(this)
        binding.formTitle.setText(R.string.fill_title)
        binding.back.setOnClickListener {
            sounds.play(Sound.TAP)
            finish()
        }
        val fields = binding.formFields
        liters = Field.add(fields, R.string.fill_liters, "L", Field.Companion.Kind.DECIMAL)
        amount =
            Field.add(fields, R.string.fill_amount, getString(R.string.fuel_unit_money), Field.Companion.Kind.WHOLE)
        km = Field.add(fields, R.string.fill_km, "km", Field.Companion.Kind.WHOLE)
        SyncRead.vehicle(CopyStore.copy(this))?.odometerKm?.let { km.text = Words.thousands(it) }
        val box = layoutInflater.inflate(R.layout.view_toggle_box, fields, false) as LinearLayout
        fields.addView(box)
        SettingRows.toggle(layoutInflater, box, Setting(R.drawable.ic_vm_fuel, R.string.fill_full), full) {
            sounds.play(Sound.TAP)
            full = it
        }
        ViewNoteBinding.inflate(layoutInflater, fields, true).noteText.setText(R.string.fill_note)
        PrimaryButton(binding.formSave).idle(R.drawable.ic_vm_done_bold, R.string.fill_save, ::save)
        if (savedInstanceState == null && Motion.enabled(this)) {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.vm_enter_right, R.anim.vm_stay)
        }
    }

    override fun finish() {
        super.finish()
        if (Motion.enabled(this)) {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.vm_stay, R.anim.vm_leave_right)
        }
    }

    private fun save() {
        val entry = FillForm.read(liters, amount, km, full, LocalDate.now()) ?: return failed()
        val refused = Changes.submit(
            this,
            ChangeKinds.FUEL_ENTRY,
            entry,
            FuelEntryChange.serializer(),
            getString(R.string.fill_label),
        )
        if (refused != null) return failed()
        val button = PrimaryButton(binding.formSave)
        button.done(R.string.fill_saved)
        sounds.play(Sound.SUCCESS)
        Haptics.success(binding.formSave.root)
        binding.root.postDelayed({
            setResult(RESULT_OK, Intent().putExtra(EXTRA_MESSAGE, getString(R.string.toast_fill_sent)))
            finish()
        }, Motion.ms(this, DONE_MS).coerceAtLeast(MIN_DONE_MS))
    }

    private fun failed() {
        sounds.play(Sound.ERROR)
    }

    companion object {
        /** Message à afficher en haut de l'écran au retour. */
        const val EXTRA_MESSAGE = "message"
        private const val DONE_MS = 800L
        private const val MIN_DONE_MS = 200L
    }
}

/** Lecture et vérification des champs du plein (bornes de Vera : 0 < litres ≤ 300, km et montant ≤ 2 000 000). */
internal object FillForm {
    private const val MAX_LITERS = 300.0
    private const val MAX_NUMBER = 2_000_000.0

    fun read(liters: Field, amount: Field, km: Field, full: Boolean, today: LocalDate): FuelEntryChange? {
        val l = liters.number()?.takeIf { it > 0 && it <= MAX_LITERS }
        val k = km.number()?.takeIf { it >= 0 && it <= MAX_NUMBER && it % 1.0 == 0.0 }
        val a = amount.number()
        val amountOk = a == null || a >= 0 && a <= MAX_NUMBER
        liters.error(if (l == null) "Entre 0,1 et 300 litres" else null)
        km.error(if (k == null) "Kilométrage du compteur, en km" else null)
        amount.error(if (amountOk) null else "Montant en F CFA")
        return if (l != null && k != null && amountOk) {
            FuelEntryChange(today.toString(), k.toInt(), l, a?.toInt(), full)
        } else {
            null
        }
    }
}
