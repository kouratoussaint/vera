package com.fasosoft.vera.mobile.ui

import android.app.Dialog
import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import androidx.annotation.DrawableRes
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.databinding.ViewSheetBinding

/**
 * Fenêtre qui monte du bas (maquette MobileEntretien : 420 ms, fond assombri) : titre, bouton
 * fermer, contenu, grand bouton d'enregistrement, et un bouton secondaire au besoin. Sans
 * mouvement (réglage Animations), elle apparaît d'un coup.
 */
internal class Sheet(context: Context, title: String) {
    private val dialog = Dialog(context, R.style.VeraMobile_Sheet)
    private val b = ViewSheetBinding.inflate(LayoutInflater.from(context))
    val content: LinearLayout get() = b.sheetContent
    val save = PrimaryButton(b.sheetSave)

    init {
        b.sheetTitle.text = title
        b.sheetClose.setOnClickListener { dismiss() }
        dialog.setContentView(b.root)
        dialog.window?.apply {
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setGravity(Gravity.BOTTOM)
            if (!com.fasosoft.vera.mobile.motion.Motion.enabled(context)) setWindowAnimations(0)
        }
    }

    fun secondary(label: String, @DrawableRes icon: Int? = null, action: () -> Unit) {
        b.sheetSecondary.text = label
        b.sheetSecondary.visibility = View.VISIBLE
        b.sheetSecondary.setOnClickListener { action() }
        Icons.lead(b.sheetSecondary, icon, ICON_DP, R.color.vm_text)
    }

    /** Un bouton au trait de plus, au-dessus du grand bouton (« Rendre à Vera », 0.12). */
    fun outline(label: String, @DrawableRes icon: Int, action: () -> Unit): Button {
        val button = LayoutInflater.from(
            b.root.context,
        ).inflate(R.layout.view_sheet_outline, b.sheetMore, false) as Button
        button.text = label
        button.setOnClickListener { action() }
        Icons.lead(button, icon, ICON_DP, R.color.vm_text)
        b.sheetMore.addView(button)
        return button
    }

    /** Sans grand bouton (Bilan du mois, Aide : 0.18). */
    fun noSave() {
        b.sheetSave.root.visibility = View.GONE
    }

    fun noSecondary() {
        b.sheetSecondary.visibility = View.GONE
    }

    /** Vide le contenu, pour passer à l'étape suivante dans la même fenêtre. */
    fun clear(title: String) {
        b.sheetTitle.text = title
        b.sheetContent.removeAllViews()
        b.sheetMore.removeAllViews()
        noSecondary()
    }

    fun onDismiss(action: () -> Unit) = dialog.setOnDismissListener { action() }

    fun show() = dialog.show()

    fun dismiss() = dialog.dismiss()

    private companion object {
        const val ICON_DP = 20
    }
}
