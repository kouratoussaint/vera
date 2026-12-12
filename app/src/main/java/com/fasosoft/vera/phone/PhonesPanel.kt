package com.fasosoft.vera.phone

import android.content.res.ColorStateList
import android.view.View
import android.widget.FrameLayout
import com.fasosoft.vera.R
import com.fasosoft.vera.core.sync.ConfirmCode
import com.fasosoft.vera.core.sync.SyncProtocol
import com.fasosoft.vera.databinding.ActivityPhonesBinding
import com.fasosoft.vera.ui.Motion
import com.fasosoft.vera.ui.themeColor

/** Les états du panneau de droite (maquette 11). */
enum class PhonesMode { IDLE, QR, EXPIRED, CONFIRM, PAIRING, DONE }

/**
 * Panneau de droite de « Téléphones associés » (v0.69) : un état visible à la fois, qui entre en
 * glissant légèrement depuis la droite ; compte à rebours du QR code (ambre sous 20 s).
 */
internal class PhonesPanel(private val binding: ActivityPhonesBinding) {
    var mode = PhonesMode.IDLE
        private set

    private val views = mapOf(
        PhonesMode.IDLE to binding.modeIdle,
        PhonesMode.QR to binding.modeQr,
        PhonesMode.EXPIRED to binding.modeExpired,
        PhonesMode.CONFIRM to binding.modeConfirm,
        PhonesMode.PAIRING to binding.modePairing,
        PhonesMode.DONE to binding.modeDone,
    )

    init {
        val context = binding.root.context
        tintRound(binding.expiredIcon, R.attr.veraWarningSoft, R.attr.veraWarning)
        tintRound(binding.confirmIcon, R.attr.veraAccentFaint, R.attr.veraAccent)
        tintRound(binding.doneIcon, R.attr.veraPositive, R.attr.veraOnAccent)
        binding.code.setTextColor(context.themeColor(R.attr.veraText))
        views.forEach { (key, view) -> view.visibility = if (key == mode) View.VISIBLE else View.GONE }
    }

    fun show(next: PhonesMode) {
        if (next == mode) return
        views.getValue(mode).visibility = View.GONE
        mode = next
        val view = views.getValue(next)
        view.visibility = View.VISIBLE
        if (!Motion.allowed()) return
        view.alpha = 0f
        view.translationX = view.resources.displayMetrics.density * ENTER_DP
        view.animate().alpha(1f).translationX(0f).setDuration(ENTER_MS).start()
    }

    fun confirm(ask: PairingAsk) {
        binding.wants.text = binding.root.context.getString(R.string.phones_wants, ask.phoneName)
        binding.code.text = ConfirmCode.display(ask.code)
        binding.code.contentDescription = ask.code.toCharArray().joinToString(" ")
    }

    fun done(name: String) {
        binding.done.text = binding.root.context.getString(R.string.phones_done, name)
    }

    /** Compte à rebours : « 1:47 », barre proportionnelle, ambre à 20 s et moins. */
    fun countdown(remaining: Long) {
        val context = binding.root.context
        val color = context.themeColor(if (remaining <= WARN_S) R.attr.veraWarning else R.attr.veraAccent)
        binding.countdown.text = context.getString(R.string.phones_countdown, remaining / MINUTE, remaining % MINUTE)
        binding.countdown.setTextColor(color)
        binding.bar.backgroundTintList = ColorStateList.valueOf(color)
        val track = (binding.bar.parent as View).width
        val params = binding.bar.layoutParams as FrameLayout.LayoutParams
        params.width = if (track == 0) {
            FrameLayout.LayoutParams.MATCH_PARENT
        } else {
            (track * remaining / SyncProtocol.PAIRING_SECONDS).toInt()
        }
        binding.bar.layoutParams = params
    }

    private fun tintRound(view: android.widget.ImageView, background: Int, icon: Int) {
        val context = view.context
        view.backgroundTintList = ColorStateList.valueOf(context.themeColor(background))
        view.imageTintList = ColorStateList.valueOf(context.themeColor(icon))
    }

    private companion object {
        const val WARN_S = 20L
        const val MINUTE = 60L
        const val ENTER_MS = 340L
        const val ENTER_DP = 40f
    }
}
