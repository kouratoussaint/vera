package com.fasosoft.vera.mobile.screens

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.fasosoft.vera.core.sync.ChangeKinds
import com.fasosoft.vera.core.sync.SettingChange
import com.fasosoft.vera.core.sync.SettingKeys
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.car.CarColor
import com.fasosoft.vera.mobile.car.CarLook
import com.fasosoft.vera.mobile.car.CarPhoto
import com.fasosoft.vera.mobile.car.CarPrefs
import com.fasosoft.vera.mobile.car.CarShape
import com.fasosoft.vera.mobile.car.VeraCar
import com.fasosoft.vera.mobile.changes.ChangeWords
import com.fasosoft.vera.mobile.changes.Changes
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.VeraVersion
import com.fasosoft.vera.mobile.databinding.ViewCarBinding
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Icons
import com.fasosoft.vera.mobile.ui.Results
import com.fasosoft.vera.mobile.ui.Sheet
import java.io.File

/**
 * Dev Vera Mobile, Vera Mobile 0.12 (planche MobileMaVoiture) puis 0.16 (MobileVoitureVera) :
 * Réglages › Vera › Ma voiture, aussi en touchant la voiture de l'accueil. Marque, modèle et année,
 * dessin automatique ou l'une des sept silhouettes, l'une des huit couleurs : gardés par Vera 0.78 et
 * plus (envoyés comme réglages, appliqués à l'arrêt), sinon sur le téléphone. La photo reste sur le
 * téléphone. Rien ne change avant « Enregistrer ».
 */
internal class CarSheet private constructor(private val context: Context, private val actions: ScreenActions) {
    private val prefs = CarPrefs(context)
    private val name = SyncRead.vehicle(CopyStore.copy(context))?.name?.takeIf { it.isNotBlank() }
    private val sheet = Sheet(context, context.getString(R.string.car_title))
    private val b = ViewCarBinding.inflate(LayoutInflater.from(context), sheet.content, true)
    private val keeps = VeraVersion.keepsCar(context)
    private val vera = if (keeps) VeraCar.read(context) else VeraCar()
    private var shape: CarShape? = vera.body ?: prefs.shape
    private var color = vera.color ?: prefs.color
    private val fields = CarModelFields(b.carModelRow, b.carYearRow, vera, keeps)
    private val pending = File(context.cacheDir, PENDING)

    /** Photo : null, celle déjà gardée ; sinon la nouvelle (dans le cache) ou false pour l'enlever. */
    private var photo: Boolean? = null

    private fun open() {
        actions.play(Sound.SHEET)
        Icons.lead(b.carModelLabel, R.drawable.ic_vm_license)
        b.carModelNote.setText(if (keeps) R.string.car_model_note else R.string.car_model_old)
        fields.onChange { preview() }
        Icons.lead(b.carShapeLabel, R.drawable.ic_vm_car)
        Icons.lead(b.carColorLabel, R.drawable.ic_vm_paint)
        shapes()
        colors()
        b.carPhoto.setOnClickListener { pick() }
        b.carPhotoRemove.setOnClickListener {
            actions.play(Sound.TAP)
            photo = false
            preview()
        }
        sheet.save.idle(R.drawable.ic_vm_done_bold, R.string.task_save) { save() }
        preview()
        sheet.show()
    }

    private fun shapes() {
        val choices = listOf<CarShape?>(null) + CarShape.entries
        val chips = choices.map { choice ->
            val chip = LayoutInflater.from(context).inflate(R.layout.item_car_chip, b.carShapes, false) as TextView
            chip.text = context.getString(choice?.label ?: R.string.car_auto)
            b.carShapes.addView(chip)
            choice to chip
        }
        chips.forEach { (choice, chip) ->
            chip.isSelected = choice == shape
            chip.setOnClickListener {
                actions.play(Sound.TAP)
                shape = choice
                chips.forEach { (other, view) -> view.isSelected = other == choice }
                preview()
            }
        }
    }

    private fun colors() {
        val density = context.resources.displayMetrics.density
        val swatches = CarColor.entries.map { choice ->
            val cell = LinearLayout(context)
            cell.gravity = android.view.Gravity.CENTER
            val dot = View(context)
            dot.contentDescription = context.getString(choice.label)
            val size = (SWATCH_DP * density).toInt()
            cell.addView(dot, LinearLayout.LayoutParams(size, size))
            b.carColors.addView(cell, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
            choice to dot
        }
        swatches.forEach { (choice, dot) ->
            dot.background = swatch(choice, choice == color)
            dot.setOnClickListener {
                actions.play(Sound.TAP)
                color = choice
                swatches.forEach { (other, view) -> view.background = swatch(other, other == choice) }
                preview()
            }
        }
    }

    private fun swatch(choice: CarColor, chosen: Boolean): GradientDrawable {
        val density = context.resources.displayMetrics.density
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(choice.top, choice.bottom)).apply {
            shape = GradientDrawable.OVAL
            val ring = if (chosen) ContextCompat.getColor(context, R.color.vm_accent) else choice.stroke
            setStroke(((if (chosen) CHOSEN_RING else RING) * density).toInt(), ring)
        }
    }

    /** Aperçu, explication et boutons de la photo d'après les choix en cours. */
    private fun preview() {
        val typed = fields.draft()
        b.carName.text = typed.full ?: name ?: context.getString(R.string.car_name_none)
        val look = CarLook.of(name, shape, color, typed)
        val file = when (photo) {
            true -> pending
            false -> null
            null -> prefs.photo.takeIf { it.isFile }
        }
        val bitmap = file?.let { CarPhoto.load(it, b.carPreview.width.coerceAtLeast(MIN_WIDTH)) }
        if (bitmap != null) b.carPreview.photo(bitmap) else b.carPreview.car(look.shape, look.color)
        val shapeName = context.getString(look.shape.label)
        b.carReason.text = when {
            bitmap != null -> context.getString(R.string.car_reason_photo)
            look.chosen -> context.getString(R.string.car_reason_chosen, shapeName)
            look.guess != null -> context.getString(R.string.car_reason_auto, shapeName, look.guess.shown)
            else -> context.getString(R.string.car_reason_unknown, shapeName)
        }
        b.carColorLabel.text = context.getString(R.string.car_color_label, context.getString(color.label))
        b.carPhoto.setText(if (bitmap != null) R.string.car_photo_change else R.string.car_photo_add)
        Icons.lead(b.carPhoto, R.drawable.ic_vm_photo, ICON_DP, R.color.vm_text)
        b.carPhotoRemove.visibility = if (bitmap != null) View.VISIBLE else View.GONE
    }

    /** Choisir une photo (sélecteur d'Android, sans autorisation) ; copiée réduite en attendant « Enregistrer ». */
    private fun pick() {
        actions.play(Sound.TAP)
        val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        Results.launch(context, ActivityResultContracts.PickVisualMedia(), request) { uri ->
            if (uri == null) return@launch
            val main = Handler(Looper.getMainLooper())
            Thread {
                val ok = runCatching { CarPhoto.import(context.contentResolver, uri, pending) }.getOrDefault(false)
                main.post {
                    if (ok) {
                        photo = true
                        preview()
                    } else {
                        actions.play(Sound.ERROR)
                        actions.toast(context.getString(R.string.car_photo_failed))
                    }
                }
            }.start()
        }
    }

    private fun save() {
        if (keeps && !send()) return
        prefs.shape = shape
        prefs.color = color
        when (photo) {
            true -> {
                prefs.photo.parentFile?.mkdirs()
                pending.copyTo(prefs.photo, overwrite = true)
                pending.delete()
            }
            false -> prefs.photo.delete()
            null -> Unit
        }
        sheet.dismiss()
        actions.play(Sound.SUCCESS)
        actions.toast(context.getString(if (keeps) R.string.toast_setting_sent else R.string.car_saved))
        actions.refresh()
    }

    /** Vera 0.78 et plus : chaque valeur changée part dans la file comme un réglage (`vehicle.*`). */
    private fun send(): Boolean {
        if (!fields.check()) {
            actions.play(Sound.ERROR)
            return false
        }
        val wanted = fields.draft().copy(body = shape, color = color)
        val refused = wanted.changesFrom(vera).mapNotNull { (key, value) ->
            Changes.submit(
                context,
                ChangeKinds.SETTING,
                SettingChange(key, value),
                SettingChange.serializer(),
                context.getString(LABELS.getValue(key)),
            )
        }
        if (refused.isNotEmpty()) {
            actions.play(Sound.ERROR)
            actions.toast(ChangeWords.reason(refused.first()))
        }
        return refused.isEmpty()
    }

    companion object {
        private const val PENDING = "voiture-choisie.jpg"
        private const val SWATCH_DP = 36
        private const val RING = 1
        private const val CHOSEN_RING = 3
        private const val ICON_DP = 20
        private const val MIN_WIDTH = 560
        private val LABELS = mapOf(
            SettingKeys.VEHICLE_MAKE to R.string.label_make,
            SettingKeys.VEHICLE_MODEL to R.string.label_model,
            SettingKeys.VEHICLE_YEAR to R.string.label_year,
            SettingKeys.VEHICLE_BODY to R.string.label_body,
            SettingKeys.VEHICLE_COLOR to R.string.label_color,
        )

        fun show(context: Context, actions: ScreenActions) = CarSheet(context, actions).open()
    }
}
