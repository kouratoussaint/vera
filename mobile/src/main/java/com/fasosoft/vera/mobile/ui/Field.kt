package com.fasosoft.vera.mobile.ui

import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.core.widget.doAfterTextChanged
import com.fasosoft.vera.mobile.databinding.ItemFieldBinding
import com.fasosoft.vera.mobile.motion.Feedback

/** Un champ de formulaire (maquettes MobilePlein, MobileEntretien) : saisie, lecture du nombre, erreur. */
internal class Field(private val b: ItemFieldBinding) {
    val view: View get() = b.root

    var text: String
        get() = b.fieldInput.text.toString()
        set(value) = b.fieldInput.setText(value)

    /** Nombre saisi (« 32 300 », « 38,5 ») ; null si vide ou illisible. */
    fun number(): Double? = parse(text)

    fun error(message: String?) {
        b.fieldError.text = message
        b.fieldError.visibility = if (message == null) View.GONE else View.VISIBLE
        if (message != null) Feedback.shake(b.fieldBox)
    }

    /** [action] à chaque lettre tapée (0.16 : aperçu de « Ma voiture »). */
    fun onChange(action: () -> Unit) = b.fieldInput.doAfterTextChanged { action() }

    /** Champ grisé, non modifiable (0.16 : Vera trop ancienne pour garder le modèle). */
    fun lock() {
        b.fieldInput.isEnabled = false
        b.fieldBox.alpha = LOCKED_ALPHA
    }

    fun clickOnly(open: () -> Unit) {
        b.fieldInput.isFocusable = false
        b.fieldInput.isCursorVisible = false
        b.fieldInput.setOnClickListener { open() }
        b.fieldBox.setOnClickListener { open() }
    }

    companion object {
        private const val LOCKED_ALPHA = 0.5f

        /** Sortes de saisie. */
        enum class Kind(val input: Int) {
            WHOLE(InputType.TYPE_CLASS_NUMBER),
            DECIMAL(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL),
            TEXT(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS),
            PASSWORD(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD),

            /** Adresse du boîtier OBD Wi-Fi, « 192.168.0.10:35000 » (0.9). */
            ADDRESS(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI),
        }

        fun add(parent: ViewGroup, @StringRes label: Int, unit: String, kind: Kind): Field {
            val b = ItemFieldBinding.inflate(LayoutInflater.from(parent.context), parent, true)
            b.fieldLabel.setText(label)
            b.fieldUnit.text = unit
            b.fieldInput.inputType = kind.input
            if (kind == Kind.PASSWORD) b.fieldInput.typeface = android.graphics.Typeface.DEFAULT
            b.fieldInput.contentDescription = parent.context.getString(label)
            return Field(b)
        }

        fun parse(text: String): Double? = text.filterNot { it.isWhitespace() || it == ' ' || it == ' ' }
            .replace(',', '.').takeIf { it.isNotEmpty() }?.toDoubleOrNull()
    }
}
