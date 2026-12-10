package com.fasosoft.vera.launcher

import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.launcher.MediaBlock
import com.fasosoft.vera.feature.launcher.normalize
import com.fasosoft.vera.ui.Motion
import com.fasosoft.vera.ui.home.HomeViews

/* Lanceur : bloc média (B), d'après les sessions média d'Android. */

internal fun HomeViews.media(ui: LauncherUi) {
    val block = root.findViewById<View>(R.id.launcherMedia) ?: return
    block.visibility = if (ui.config.media == MediaBlock.HIDDEN) View.GONE else View.VISIBLE
    val media = ui.media
    when {
        !ui.mediaAccess -> idle(
            R.string.launcher_media_access_source,
            R.string.launcher_media_access_title,
            R.string.launcher_media_access_detail,
        )
        media == null -> idle(
            R.string.launcher_media_none_source,
            R.string.launcher_media_none_title,
            R.string.launcher_media_none_detail,
        )
        else -> playing(media)
    }
}

/** Rien à montrer : une invitation, sans commandes ni barre. */
private fun HomeViews.idle(@StringRes source: Int, @StringRes title: Int, @StringRes detail: Int) {
    text(R.id.launcherMediaSource, context.getString(source))
    text(R.id.launcherMediaTitle, context.getString(title))
    text(R.id.launcherMediaSubtitle, context.getString(detail))
    show(R.id.launcherMediaControls, false)
    show(R.id.launcherMediaTrack, false)
    art(null)
}

private fun HomeViews.playing(media: MediaNow) {
    val plain = root.findViewById<View>(R.id.launcherMediaSource)?.tagValue("plain") != null
    val source = when {
        plain -> media.source
        media.playing -> context.getString(R.string.launcher_media_playing, media.source)
        else -> context.getString(R.string.launcher_media_paused, media.source)
    }
    text(R.id.launcherMediaSource, source)
    val title = media.title ?: media.source
    val shown = root.findViewById<TextView>(R.id.launcherMediaTitle)?.text?.toString()
    val details = {
        text(R.id.launcherMediaTitle, title)
        text(R.id.launcherMediaSubtitle, media.subtitle.orEmpty())
        art(media)
    }
    // v0.16 : fondu enchaîné au changement de morceau
    val block = root.findViewById<View>(R.id.launcherMedia)
    if (block != null && !shown.isNullOrEmpty() && shown != title) Motion.crossfade(block, details) else details()
    show(R.id.launcherMediaControls, true)
    val progress = media.progress()
    show(R.id.launcherMediaTrack, progress != null)
    progress?.let { weights(it) }
    root.findViewById<ImageView>(R.id.launcherMediaPlay)?.apply {
        setImageResource(if (media.playing) R.drawable.ic_m_pause else R.drawable.ic_m_play)
        contentDescription = context.getString(
            if (media.playing) R.string.launcher_media_pause else R.string.launcher_media_play,
        )
    }
}

/** Pochette de l'album si l'appli la donne ; sinon le fond de la maquette et son icône. */
private fun HomeViews.art(media: MediaNow?) {
    val art = root.findViewById<ImageView>(R.id.launcherMediaArt) ?: return
    val icon = root.findViewById<ImageView>(R.id.launcherMediaIcon)
    val bitmap = media?.art
    art.setImageBitmap(bitmap)
    if (icon?.drawable == null) return
    icon.visibility = if (bitmap == null) View.VISIBLE else View.GONE
    val radio = media != null && RADIO_WORDS.any { it in normalize(media.source) }
    val carbone = root.findViewById<View>(R.id.launcherLiveRpm) != null
    icon.setImageResource(if (radio || (media == null && carbone)) R.drawable.ic_m_radio else R.drawable.ic_m_music)
}

private fun HomeViews.weights(progress: Float) {
    val bar = root.findViewById<View>(R.id.launcherMediaBar) ?: return
    val rest = root.findViewById<View>(R.id.launcherMediaRest) ?: return
    (bar.layoutParams as LinearLayout.LayoutParams).weight = progress
    (rest.layoutParams as LinearLayout.LayoutParams).weight = 1f - progress
    bar.requestLayout()
}

private val RADIO_WORDS = listOf("radio", "fm", "tuner")
