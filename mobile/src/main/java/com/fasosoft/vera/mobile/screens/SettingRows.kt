package com.fasosoft.vera.mobile.screens

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.databinding.ItemSettingBinding

/** Icône et titre d'une ligne de réglage. */
internal class Setting(@DrawableRes val icon: Int, @StringRes val title: Int, @StringRes val detail: Int? = null)

/** Valeur affichée d'un réglage de Vera, et si elle attend d'être appliquée. */
internal class Shown(val text: String, val pending: Boolean)

/** Lignes d'une carte de réglages : avec un interrupteur, ou une flèche qui ouvre un écran. */
internal object SettingRows {
    fun toggle(
        inflater: LayoutInflater,
        parent: ViewGroup,
        setting: Setting,
        on: Boolean,
        change: (Boolean) -> Unit,
    ): ItemSettingBinding {
        val row = base(inflater, parent, setting)
        detail(row, setting)
        row.settingToggle.visibility = View.VISIBLE
        row.settingToggle.set(on, animate = false)
        row.root.isClickable = true
        row.root.contentDescription = null
        row.root.setOnClickListener {
            val value = !row.settingToggle.on
            row.settingToggle.set(value)
            change(value)
        }
        return row
    }

    fun link(inflater: LayoutInflater, parent: ViewGroup, setting: Setting, open: () -> Unit): ItemSettingBinding {
        val row = base(inflater, parent, setting)
        detail(row, setting)
        row.settingChevron.visibility = View.VISIBLE
        row.root.setOnClickListener { open() }
        return row
    }

    /** Ligne avec sa valeur à droite ; [pending] la colore en ambre (changement en attente). */
    fun value(
        inflater: LayoutInflater,
        parent: ViewGroup,
        setting: Setting,
        value: Shown,
        open: () -> Unit,
    ): ItemSettingBinding {
        val row = link(inflater, parent, setting, open)
        row.settingValue.text = value.text
        row.settingValue.visibility = View.VISIBLE
        val color = if (value.pending) R.color.vm_warning else R.color.vm_text_soft
        row.settingValue.setTextColor(ContextCompat.getColor(parent.context, color))
        return row
    }

    private fun detail(row: ItemSettingBinding, setting: Setting) {
        setting.detail?.let {
            row.settingDetail.setText(it)
            row.settingDetail.visibility = View.VISIBLE
        }
    }

    private fun base(inflater: LayoutInflater, parent: ViewGroup, setting: Setting): ItemSettingBinding {
        val row = ItemSettingBinding.inflate(inflater, parent, true)
        row.settingIcon.setImageResource(setting.icon)
        row.settingTitle.setText(setting.title)
        return row
    }
}
