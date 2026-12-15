package com.fasosoft.vera.listening

import android.Manifest
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.databinding.ActivityListeningBinding
import com.fasosoft.vera.service.ConversationState
import com.fasosoft.vera.service.ListeningState
import com.fasosoft.vera.service.MicrophonePermission
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.service.suggest
import com.fasosoft.vera.ui.Motion
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.home.orbState
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Écran « Vera écoute » (maquette) : affiche l'écoute menée par le service.
 * Ouvert par le bouton « Parler à Vera », la commande au volant, le bouton d'assistant de l'appareil
 * ou le mot de réveil « Vera ».
 */
class ListeningActivity : VeraActivity() {
    override val showsDriving = false
    override val showsReplySubtitle = false
    private lateinit var binding: ActivityListeningBinding
    private var sawSession = false

    private val microphonePermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) VeraService.listen(this) else showState(R.string.listening_need_mic, retry = true)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityListeningBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.cancel.setOnClickListener {
            VeraService.cancelListening(this)
            finish()
        }
        binding.retry.setOnClickListener { listen() }
        binding.phrases.setOnClickListener {
            startActivity(Intent(this, com.fasosoft.vera.support.PhrasesActivity::class.java))
        }
        suggestions()
        if (savedInstanceState == null) listen()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    VeraState.listening,
                    ConversationState.inProgress,
                    ConversationState.reply,
                    ConversationState.speaking,
                ) { state, talking, reply, speaking ->
                    binding.orb.state = orbState(state, speaking)
                    Triple(state, talking, reply)
                }.collect { (state, talking, reply) -> render(state, talking, reply) }
            }
        }
    }

    /**
     * v0.44 : suggestions à toucher ; une suggestion touchée vaut une phrase dite. v0.61 : à l'arrêt
     * (contrôles, autonomie, bilan, aide) ou en roulant (musique, station, appel, heure).
     */
    private fun suggestions() {
        val gap = resources.getDimensionPixelSize(R.dimen.suggestion_gap)
        val moving = (VeraState.speed.value.speedKmh ?: 0) >= MOVING_KMH
        val list = if (moving) R.array.listening_suggestions_moving else R.array.listening_suggestions_stopped
        binding.suggestions.removeAllViews()
        resources.getStringArray(list).forEachIndexed { index, phrase ->
            val chip = layoutInflater.inflate(R.layout.item_suggestion, binding.suggestions, false) as TextView
            chip.text = phrase
            chip.contentDescription = getString(R.string.cd_suggestion, phrase)
            chip.setOnClickListener { VeraService.suggest(this, phrase) }
            (chip.layoutParams as LinearLayout.LayoutParams).marginStart = if (index > 0) gap else 0
            binding.suggestions.addView(chip)
        }
    }

    /** Touche voix pendant l'écoute : l'écoute repart (appui long : fin de la conversation). */
    override fun onVoiceKey() = listen()

    private fun listen() {
        if (MicrophonePermission.granted(this)) {
            VeraService.listen(this)
        } else {
            microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    /**
     * En conversation (v0.15), l'écran reste ouvert : ta phrase, la réponse de Vera, puis l'écoute
     * qui repart. Il se ferme quand la conversation se termine.
     */
    private fun render(state: ListeningState, talking: Boolean, reply: String?) {
        if (state is ListeningState.Preparing || state is ListeningState.Listening) sawSession = true
        conversation(talking, reply)
        when (state) {
            // En conversation, la reprise après un silence ne montre pas « Préparation »
            ListeningState.Preparing -> if (!talking) showState(R.string.listening_preparing, retry = false)
            is ListeningState.Listening -> {
                showState(R.string.listening_title, retry = false)
                showHeard(state.partial)
            }
            is ListeningState.Heard -> heard(state.text, talking)
            ListeningState.Nothing -> showState(R.string.listening_nothing, retry = true)
            ListeningState.Error -> showState(R.string.listening_error, retry = true)
            ListeningState.NeedsMicrophone -> showState(R.string.listening_need_mic, retry = true)
            // Conversation terminée (ou annulée) : l'écran se ferme, une fois la réponse lue (v0.79)
            ListeningState.Idle -> if (sawSession && !talking) closeAfterReply(reply)
        }
    }

    /** Bouton Terminer, réponse de Vera et rappel pour finir, pendant une conversation. */
    private fun conversation(talking: Boolean, reply: String?) {
        binding.cancel.setText(if (talking) R.string.conversation_end else R.string.listening_cancel)
        binding.hint.setText(if (talking) R.string.conversation_hint else R.string.listening_hint)
        // v0.79 : la réponse reste écrite après la fin de la conversation
        binding.reply.visibility = if (reply != null) View.VISIBLE else View.GONE
        binding.reply.text = reply?.let { getString(R.string.conversation_reply, it) }
    }

    /** v0.79 : l'écran reste le temps de lire la réponse, puis se ferme (sauf si une écoute repart). */
    private fun closeAfterReply(reply: String?) {
        if (reply == null) {
            finish()
            return
        }
        binding.root.postDelayed({
            val idle = VeraState.listening.value == ListeningState.Idle
            if (idle && !ConversationState.inProgress.value && !isFinishing) finish()
        }, ConversationState.readMs(reply))
    }

    /** Un résultat ne ferme l'écran que hors conversation, et s'il vient de l'écoute affichée ici. */
    private fun heard(text: String, talking: Boolean) {
        if (!sawSession) return
        showHeard(text)
        if (talking) {
            showState(R.string.conversation_answering, retry = false)
        } else {
            binding.root.postDelayed({ if (!ConversationState.inProgress.value) finish() }, CLOSE_DELAY_MS)
        }
    }

    private fun showHeard(text: String) {
        binding.heard.text = if (text.isEmpty()) "" else getString(R.string.listening_heard, text)
    }

    private fun showState(@StringRes title: Int, retry: Boolean) {
        binding.title.setText(title)
        binding.retry.visibility = if (retry) View.VISIBLE else View.GONE
        binding.hint.visibility = if (retry) View.GONE else View.VISIBLE
    }

    companion object {
        private const val CLOSE_DELAY_MS = 1_200L
        private const val MOVING_KMH = 10

        /**
         * Ouvre l'écran d'écoute. Depuis l'accueil, l'orbe [from] grandit jusqu'au centre de
         * l'écran (250 ms, v0.16), à l'arrêt seulement.
         */
        fun open(context: Context, from: View? = null) {
            val intent = Intent(context, ListeningActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val options = from?.takeIf { Motion.allowed() && it.width > 0 }?.let {
                ActivityOptions.makeScaleUpAnimation(it, 0, 0, it.width, it.height).toBundle()
            }
            context.startActivity(intent, options)
        }
    }
}
