package com.fasosoft.vera.ui

import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.service.ConversationState
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * v0.79 (rapport du porteur, 15 déc. : « Vera n'écrit plus toutes ses réponses ») : quand une
 * réponse ouvre un autre écran (carnet, réglages, thème…), l'écran d'écoute est couvert et la
 * réponse n'était plus écrite. Sur tous les écrans de Vera sauf l'écoute, la réponse s'écrit en bas,
 * au-dessus de « Arrête de parler », pendant qu'elle parle puis le temps de la lire.
 */
internal object ReplySubtitle {
    private const val ABOVE_HUSH_DP = 84f

    fun attach(activity: VeraActivity) {
        val view = activity.layoutInflater.inflate(R.layout.view_reply_subtitle, null) as TextView
        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
        ).apply {
            bottomMargin =
                activity.resources.getDimensionPixelSize(R.dimen.hush_bottom) + activity.dp(ABOVE_HUSH_DP).toInt()
        }
        activity.addContentView(view, params)
        view.visibility = View.GONE
        val hide = Runnable { view.visibility = View.GONE }
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                ConversationState.speaking.combine(ConversationState.reply) { speaking, reply -> speaking to reply }
                    .collect { (speaking, reply) ->
                        view.removeCallbacks(hide)
                        when {
                            reply == null || !ConversationState.recent() -> view.visibility = View.GONE
                            speaking -> {
                                view.text = reply
                                view.visibility = View.VISIBLE
                            }
                            view.visibility == View.VISIBLE -> view.postDelayed(hide, ConversationState.readMs(reply))
                        }
                    }
            }
        }
    }
}
