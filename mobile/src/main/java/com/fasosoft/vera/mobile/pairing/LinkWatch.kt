package com.fasosoft.vera.mobile.pairing

import androidx.activity.ComponentActivity
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.lifecycleScope
import com.fasosoft.vera.core.sync.PairingCode
import com.fasosoft.vera.mobile.BluetoothAccess
import com.fasosoft.vera.mobile.PairingStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Où en est la liaison avec la Vera associée (pastille de l'en-tête, bandeau de l'accueil). */
enum class LinkState {
    SEARCHING,
    REACHED,
    OUT_OF_RANGE,

    /** Toujours hors de portée après « Réessayer » (secousse, son d'échec). */
    STILL_OUT,

    /** Vera ne connaît plus ce téléphone (retiré dans Vera) : il faut l'associer de nouveau. */
    FORGOTTEN,

    /** Versions du protocole différentes : mettre à jour Vera ou Vera Mobile. */
    OUTDATED,
    ;

    companion object {
        /** État après une vérification : [asked] si l'utilisateur l'a demandée (« Réessayer »). */
        internal fun after(problem: Problem?, asked: Boolean): LinkState = when (problem) {
            null -> REACHED
            Problem.UNKNOWN -> FORGOTTEN
            Problem.VERSION -> OUTDATED
            else -> if (asked) STILL_OUT else OUT_OF_RANGE
        }
    }
}

/**
 * Vérifie que la Vera associée répond (liaison chiffrée, puis « bye ») : à l'ouverture de l'appli,
 * puis à chaque « Réessayer » ou « Vérifier ». Les écrans suivent l'état avec [observe] ; [fresh]
 * vaut vrai pour un nouvel état, faux pour l'état déjà connu donné à l'abonnement.
 */
class LinkWatch(private val activity: ComponentActivity) {
    var state = LinkState.SEARCHING
        private set

    /** La dernière vérification a été demandée par l'utilisateur. */
    var asked = false
        private set
    private var running = false
    private val listeners = mutableListOf<(LinkState, Boolean) -> Unit>()
    private val access = BluetoothAccess(activity) { publish(LinkState.OUT_OF_RANGE) }

    internal fun observe(listener: (state: LinkState, fresh: Boolean) -> Unit) {
        listeners += listener
        listener(state, false)
    }

    /** Les écrans changent : on oublie leurs abonnements. */
    internal fun clear() = listeners.clear()

    fun check(asked: Boolean) {
        if (running) return
        val code = PairingStore.load(activity)
        when {
            // Secret illisible (coffre d'Android effacé) : il faut associer de nouveau
            code == null -> publish(LinkState.FORGOTTEN)
            !asked && !access.granted() -> publish(LinkState.OUT_OF_RANGE)
            else -> access.then { reach(code, asked) }
        }
    }

    private fun reach(code: PairingCode, asked: Boolean) {
        running = true
        this.asked = asked
        publish(LinkState.SEARCHING)
        activity.lifecycleScope.launch {
            val problem = withContext(Dispatchers.IO) { PairingSession(activity).reach(code) }
            running = false
            publish(LinkState.after(problem, asked))
        }
    }

    @VisibleForTesting
    internal fun publish(next: LinkState) {
        state = next
        listeners.toList().forEach { it(next, true) }
    }
}
