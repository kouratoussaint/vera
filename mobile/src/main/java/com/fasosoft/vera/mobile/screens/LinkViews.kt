package com.fasosoft.vera.mobile.screens

import android.content.Context
import android.content.res.ColorStateList
import android.view.View
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.data.Ages
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.databinding.ViewHeaderBinding
import com.fasosoft.vera.mobile.databinding.ViewLinkBannerBinding
import com.fasosoft.vera.mobile.motion.Feedback
import com.fasosoft.vera.mobile.motion.breathe
import com.fasosoft.vera.mobile.pairing.LinkState
import com.fasosoft.vera.mobile.sound.Sound

/**
 * L'état de la liaison à l'écran (maquette MobileHorsPortee) : pastille de l'en-tête, et sur
 * l'accueil le bandeau ambre avec « Réessayer » (ou « Associer de nouveau »).
 */
internal object LinkViews {
    private const val DIMMED = 0.6f

    fun chip(header: ViewHeaderBinding, state: LinkState) {
        if (state == LinkState.REACHED) {
            header.headerState.text = synced(header.root.context)
            header.headerDot.backgroundTintList = ColorStateList.valueOf(color(header.root, R.color.vm_positive))
            return
        }
        val (text, color) = when (state) {
            LinkState.SEARCHING -> R.string.chip_searching to R.color.vm_accent
            LinkState.FORGOTTEN -> R.string.chip_forgotten to R.color.vm_warning
            LinkState.OUTDATED -> R.string.chip_outdated to R.color.vm_warning
            else -> R.string.chip_out_of_range to R.color.vm_text_secondary
        }
        header.headerState.setText(text)
        header.headerDot.backgroundTintList = ColorStateList.valueOf(color(header.root, color))
    }

    /** Bandeau de l'accueil ; [content] est grisé tant que Vera n'est pas joignable. */
    fun banner(b: ViewLinkBannerBinding, content: View, state: LinkState, actions: ScreenActions) {
        b.root.visibility = if (state == LinkState.REACHED) View.GONE else View.VISIBLE
        content.alpha = if (state == LinkState.REACHED || state == LinkState.SEARCHING) 1f else DIMMED
        val searching = state == LinkState.SEARCHING
        b.bannerWait.visibility = if (searching) View.VISIBLE else View.GONE
        b.bannerIcon.visibility = if (searching) View.GONE else View.VISIBLE
        val (title, text) = texts(state)
        b.bannerTitle.setText(title)
        val readAt = CopyStore.copy(b.root.context).readAt
        if (text == R.string.banner_off_text && readAt != null) {
            b.bannerText.text = b.root.context.getString(R.string.banner_data_text, Ages.moment(readAt))
        } else {
            b.bannerText.setText(text)
        }
        val again = state == LinkState.FORGOTTEN
        b.bannerAction.visibility = if (searching || state == LinkState.OUTDATED) View.GONE else View.VISIBLE
        b.bannerAction.setText(if (again) R.string.banner_pair_again else R.string.banner_retry)
        b.bannerAction.setOnClickListener {
            actions.play(Sound.TAP)
            if (again) actions.forgetVera() else actions.link.check(asked = true)
        }
    }

    /** Ce qui accompagne un nouvel état : secousse et son d'échec, ou son et message de réussite. */
    fun react(view: View, state: LinkState, actions: ScreenActions) {
        when {
            state == LinkState.STILL_OUT -> {
                Feedback.shake(view)
                actions.play(Sound.ERROR)
            }
            state == LinkState.REACHED && actions.link.asked -> {
                actions.play(Sound.SYNC)
                actions.toast(view.context.getString(R.string.toast_synced))
            }
        }
    }

    private fun texts(state: LinkState) = when (state) {
        LinkState.SEARCHING -> R.string.banner_search_title to R.string.banner_search_text
        LinkState.STILL_OUT -> R.string.banner_still_title to R.string.banner_still_text
        LinkState.FORGOTTEN -> R.string.banner_forgotten_title to R.string.banner_forgotten_text
        LinkState.OUTDATED -> R.string.banner_outdated_title to R.string.problem_version
        else -> R.string.banner_off_title to R.string.banner_off_text
    }

    /** « Synchronisé · à l'instant », « Synchronisé · 2 min ». */
    fun synced(context: Context): String {
        val ago = CopyStore.syncedAt(context)?.let { Ages.since(System.currentTimeMillis(), it) }
        return if (ago ==
            null
        ) {
            context.getString(R.string.chip_synced_now)
        } else {
            context.getString(R.string.chip_synced_ago, ago)
        }
    }

    /** En-tête d'un écran de données : la pastille suit la liaison. */
    fun header(header: ViewHeaderBinding, actions: ScreenActions) {
        header.headerDot.breathe()
        actions.link.observe { state, _ -> chip(header, state) }
    }

    private fun color(view: View, @ColorRes id: Int) = ContextCompat.getColor(view.context, id)
}
