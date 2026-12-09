package com.fasosoft.vera.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Conversation à la voix (v0.15) : en cours ou non, et la dernière réponse de Vera, affichée sur
 * l'écran d'écoute. Rien n'est gardé une fois la conversation terminée.
 */
object ConversationState {
    private val active = MutableStateFlow(false)
    private val answer = MutableStateFlow<String?>(null)

    val inProgress: StateFlow<Boolean> = active.asStateFlow()
    val reply: StateFlow<String?> = answer.asStateFlow()

    fun update(inProgress: Boolean) {
        active.value = inProgress
        if (!inProgress) answer.value = null
    }

    fun replied(text: String?) {
        answer.value = text
    }
}
