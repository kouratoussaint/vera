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

    fun update(inProgress: Boolean) {
        active.value = inProgress
        if (!inProgress) answer.value = null
    }

    fun replied(text: String?) {
        answer.value = text
    }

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
