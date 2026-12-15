package com.fasosoft.vera.mobile.ui

import android.view.View
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.databinding.ViewPrimaryButtonBinding

/**
 * Grand bouton des maquettes Main et MobileEchec : au repos (icône + libellé), occupé (roue
 * d'attente, plus de toucher), puis vert avec la coche quand c'est fait.
 */
internal class PrimaryButton(private val b: ViewPrimaryButtonBinding) {
    fun idle(@DrawableRes icon: Int, @StringRes label: Int, click: () -> Unit) {
        b.buttonRoot.isActivated = false
        b.buttonRoot.isEnabled = true
        b.buttonWait.visibility = View.GONE
        b.buttonIcon.visibility = View.VISIBLE
        b.buttonIcon.setImageResource(icon)
        b.buttonLabel.setText(label)
        b.buttonRoot.setOnClickListener { click() }
    }

    /** En rouge, pour ce qui efface (« Oublier cette Vera », 0.18). */
    fun danger() {
        b.buttonRoot.setBackgroundResource(R.drawable.bg_button_danger)
    }

    fun busy(@StringRes label: Int) {
        b.buttonRoot.isEnabled = false
        b.buttonWait.visibility = View.VISIBLE
        b.buttonIcon.visibility = View.GONE
        b.buttonLabel.setText(label)
    }

    fun done(@StringRes label: Int) {
        b.buttonRoot.isEnabled = false
        b.buttonRoot.isActivated = true
        b.buttonWait.visibility = View.GONE
        b.buttonIcon.visibility = View.VISIBLE
        b.buttonIcon.setImageResource(R.drawable.ic_vm_done_bold)
        b.buttonLabel.setText(label)
    }
}
