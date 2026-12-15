package com.fasosoft.vera.service

import java.util.concurrent.CopyOnWriteArraySet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Conversation à la voix (v0.15) : en cours ou non, la dernière réponse de Vera, affichée sur
 * l'écran d'écoute, et si Vera parle en ce moment. Rien n'est gardé une fois la conversation terminée.
 */
object ConversationState {
    private val active = MutableStateFlow(false)
    private val answer = MutableStateFlow<String?>(null)
    private val talking = MutableStateFlow(false)
    private val pulses = CopyOnWriteArraySet<() -> Unit>()

    val inProgress: StateFlow<Boolean> = active.asStateFlow()
    val reply: StateFlow<String?> = answer.asStateFlow()

    /** Vrai pendant que Vera parle (réponse, salutation, alerte). */
    val speaking: StateFlow<Boolean> = talking.asStateFlow()

    /** v0.79 : heure (horloge de démarrage) de la dernière réponse, pour ne pas en montrer une vieille. */
    @Volatile
    var repliedAt: Long = 0L
        private set

    /**
     * v0.79 (rapport du porteur, 15 déc. : des réponses ne s'écrivent pas ou disparaissent aussitôt) :
     * la réponse reste après la fin de la conversation, le temps d'être lue ; elle s'efface quand une
     * nouvelle conversation commence.
     */
    fun update(inProgress: Boolean) {
        if (inProgress && !active.value) answer.value = null
        active.value = inProgress
    }

    fun replied(text: String?) {
        repliedAt = android.os.SystemClock.elapsedRealtime()
        answer.value = text
    }

    /** Vrai si la réponse date de moins de [RECENT_MS] : une salutation ou une alerte plus tard ne la remontre pas. */
    fun recent(now: Long = android.os.SystemClock.elapsedRealtime()) =
        answer.value != null && now - repliedAt < RECENT_MS

    /** Temps de lecture d'une réponse affichée : 2,5 s plus 55 ms par caractère, 9 s au plus. */
    fun readMs(text: String?): Long = (READ_BASE_MS + (text?.length ?: 0) * READ_PER_CHAR_MS).coerceAtMost(READ_MAX_MS)

    private const val RECENT_MS = 20_000L
    private const val READ_BASE_MS = 2_500L
    private const val READ_PER_CHAR_MS = 55L
    private const val READ_MAX_MS = 9_000L

    fun speaking(value: Boolean) {
        talking.value = value
    }

    /** Un mot entendu ou prononcé : fait battre les orbes affichés (sur le fil principal). */
    fun pulse() = pulses.forEach { it() }

    fun addPulseListener(listener: () -> Unit) {
        pulses += listener
    }

    fun removePulseListener(listener: () -> Unit) {
        pulses -= listener
    }
}
