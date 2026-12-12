package com.fasosoft.vera.mobile.pairing

import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import com.fasosoft.vera.core.sync.ConfirmCode
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.databinding.ItemCheckBinding
import com.fasosoft.vera.mobile.databinding.ItemStepBinding
import com.fasosoft.vera.mobile.databinding.PageCodeBinding
import com.fasosoft.vera.mobile.databinding.PageDoneBinding
import com.fasosoft.vera.mobile.databinding.PageFailBinding
import com.fasosoft.vera.mobile.databinding.PagePairBinding
import com.fasosoft.vera.mobile.databinding.ViewHeaderBinding
import com.fasosoft.vera.mobile.motion.Feedback
import com.fasosoft.vera.mobile.motion.enterScreen
import com.fasosoft.vera.mobile.motion.rise
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.sound.SoundPlayer
import com.fasosoft.vera.mobile.ui.Haptics
import com.fasosoft.vera.mobile.ui.PrimaryButton
import com.fasosoft.vera.mobile.ui.Toaster

/**
 * Les pages de l'association, d'après les maquettes : « Associe ta Vera » (Main), code à 6 chiffres
 * (même carte et mêmes boutons, pas de planche pour cet écran), « Association impossible » et
 * « Vera associée » (MobileEchec). Chaque page entre en glissant ; les sons suivent le prototype.
 */
internal class PairingPages(
    private val host: FrameLayout,
    private val sounds: SoundPlayer,
    private val toaster: Toaster,
) {
    private val inflater = LayoutInflater.from(host.context)
    private var pairPage: PagePairBinding? = null
    private var codePage: PageCodeBinding? = null

    /** Page affichée. */
    var page = Page.PAIR
        private set

    fun pair(scan: () -> Unit) {
        val b = PagePairBinding.inflate(inflater, host, false)
        header(b.header)
        b.qrSample.setImageResource(R.drawable.ic_vm_qr)
        listOf(R.string.pair_step_1, R.string.pair_step_2, R.string.pair_step_3).forEachIndexed { i, text ->
            val step = ItemStepBinding.inflate(inflater, b.steps, true)
            step.stepNumber.text = host.context.getString(R.string.step_number, i + 1)
            step.stepText.setText(text)
        }
        PrimaryButton(b.scan).idle(R.drawable.ic_vm_qr, R.string.pair_scan, scan)
        show(b.root, direction = BACK, Page.PAIR)
        b.pairCard.rise(0)
        pairPage = b
    }

    /** QR code lu : liaison en cours, le bouton attend. */
    fun connecting() {
        pairPage?.let { PrimaryButton(it.scan).busy(R.string.pair_busy) }
    }

    fun code(code: String, same: () -> Unit, different: () -> Unit) {
        val b = PageCodeBinding.inflate(inflater, host, false)
        header(b.header)
        val shown = ConfirmCode.display(code)
        b.code.text = shown
        b.code.contentDescription = host.context.getString(R.string.code_spoken, code.toList().joinToString(" "))
        PrimaryButton(b.same).idle(R.drawable.ic_vm_done_bold, R.string.code_same, same)
        b.different.setOnClickListener {
            sounds.play(Sound.TAP)
            different()
        }
        show(b.root, direction = FORWARD, Page.CODE)
        b.codeCard.rise(0)
        Feedback.pop(b.code, POP_DELAY_MS)
        sounds.play(Sound.SHEET)
        codePage = b
    }

    /** « Oui » touché : on attend la réponse du conducteur sur l'autoradio. */
    fun waiting() {
        val b = codePage ?: return
        PrimaryButton(b.same).busy(R.string.code_waiting)
        b.codeHint.setText(R.string.code_waiting_hint)
        b.different.isEnabled = false
    }

    fun failed(problem: Problem, rescan: () -> Unit, later: () -> Unit) {
        val b = PageFailBinding.inflate(inflater, host, false)
        header(b.header)
        b.failReason.setText(problem.text)
        listOf(R.string.fail_check_car, R.string.fail_check_bluetooth, R.string.fail_check_code).forEach { text ->
            val row = ItemCheckBinding.inflate(inflater, b.checks, true)
            row.checkIcon.setImageResource(R.drawable.ic_vm_done)
            row.checkText.setText(text)
        }
        PrimaryButton(b.rescan).idle(R.drawable.ic_vm_qr, R.string.fail_rescan, rescan)
        b.later.setOnClickListener {
            sounds.play(Sound.TAP)
            later()
        }
        show(b.root, direction = FORWARD, Page.FAIL)
        Feedback.pop(b.failBadge, POP_DELAY_MS)
        Feedback.shake(b.failCard)
        Haptics.tap(b.failCard)
        sounds.play(Sound.ERROR)
    }

    fun paired(next: () -> Unit) {
        val b = PageDoneBinding.inflate(inflater, host, false)
        show(b.root, direction = FORWARD, Page.DONE)
        Feedback.pop(b.doneBadge)
        b.doneTitle.rise(1)
        b.doneText.rise(2)
        sounds.play(Sound.PAIR)
        Haptics.success(b.doneBadge)
        toaster.show(host.context.getString(R.string.toast_paired))
        host.postDelayed(next, DONE_MS)
    }

    private fun header(b: ViewHeaderBinding) {
        b.headerTitle.setText(R.string.app_name)
        b.headerChip.visibility = View.GONE
    }

    private fun show(view: View, direction: Int, shown: Page) {
        page = shown
        pairPage = null
        codePage = null
        host.removeAllViews()
        host.addView(view)
        view.enterScreen(direction)
    }

    private companion object {
        const val FORWARD = 1
        const val BACK = -1
        const val POP_DELAY_MS = 200L
        const val DONE_MS = 1_800L
    }
}

/** Les pages de l'association, pour le bouton retour. */
internal enum class Page { PAIR, CODE, FAIL, DONE }
