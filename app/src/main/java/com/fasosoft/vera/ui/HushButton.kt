package com.fasosoft.vera.ui

import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.service.ConversationState
import com.fasosoft.vera.service.VeraService
import kotlinx.coroutines.launch

/**
 * Bouton « Arrête de parler » (v0.39), sur tous les écrans de Vera, visible seulement pendant
 * qu'elle parle : un appui la fait taire tout de suite. Il flotte en bas, au-dessus de la barre.
 */
internal object HushButton {
    fun attach(activity: VeraActivity) {
        val button = activity.layoutInflater.inflate(R.layout.view_hush, null)
        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
        ).apply { bottomMargin = activity.resources.getDimensionPixelSize(R.dimen.hush_bottom) }
        activity.addContentView(button, params)
        button.visibility = View.GONE
        button.setOnClickListener { VeraService.hush(activity) }
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                ConversationState.speaking.collect { speaking ->
                    button.visibility = if (speaking) View.VISIBLE else View.GONE
                }
            }
        }
    }
}
