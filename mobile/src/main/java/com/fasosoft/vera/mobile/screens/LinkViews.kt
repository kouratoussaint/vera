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
 * l'accueil le bandeau ambre avec « Réessayer » (ou « Associer de nouveau », ou « Activer le
 * Bluetooth » quand il est désactivé, 0.8).
 */
internal object LinkViews {
    private const val DIMMED = 0.6f

    fun chip(header: ViewHeaderBinding, state: LinkState) {
        if (state == LinkState.REACHED) {
            header.headerState.text = synced(header.root.context)
            tint(header, R.color.vm_positive)
            return
        }
        val (text, color) = when (state) {
            LinkState.SEARCHING -> R.string.chip_searching to R.color.vm_accent
            LinkState.FORGOTTEN -> R.string.chip_forgotten to R.color.vm_warning
            LinkState.OUTDATED -> R.string.chip_outdated to R.color.vm_warning
            LinkState.BLUETOOTH_OFF -> R.string.chip_bluetooth_off to R.color.vm_warning
            else -> R.string.chip_out_of_range to R.color.vm_text_secondary
        }
        header.headerState.setText(text)
        tint(header, color)
    }

    /** Couleur de l'état : le point de la pastille, ou l'icône de synchronisation sur l'accueil. */
    private fun tint(header: ViewHeaderBinding, @ColorRes id: Int) {
        val tint = ColorStateList.valueOf(color(header.root, id))
        header.headerDot.backgroundTintList = tint
        header.headerSync.imageTintList = tint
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
        b.bannerText.text = bannerText(b.root.context, text)
        b.bannerAction.visibility = if (searching || state == LinkState.OUTDATED) View.GONE else View.VISIBLE
        b.bannerAction.setText(LinkActions.label(state))
        b.bannerAction.setOnClickListener {
            actions.play(Sound.TAP)
            if (state == LinkState.FORGOTTEN) actions.forgetVera() else LinkActions.sync(actions)
        }
    }

    /** Avec une copie des données : de quand elles datent. */
    private fun bannerText(context: Context, text: Int): String {
        val readAt = CopyStore.copy(context).readAt
        return when {
            readAt == null -> context.getString(text)
            text == R.string.banner_off_text -> context.getString(R.string.banner_data_text, Ages.moment(readAt))
            text == R.string.banner_bluetooth_text -> context.getString(
                R.string.banner_bluetooth_data,
                Ages.moment(readAt),
            )
            else -> context.getString(text)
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
        LinkState.BLUETOOTH_OFF -> R.string.banner_bluetooth_title to R.string.banner_bluetooth_text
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
