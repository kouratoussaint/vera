package com.fasosoft.vera.phone

import android.content.Context
import androidx.core.content.edit
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.sync.ChangeBook
import com.fasosoft.vera.core.sync.ChangeEntry
import com.fasosoft.vera.core.sync.SyncMessage
import com.fasosoft.vera.feature.speed.Typing
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.DiagnosticLog
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * v0.71 (protocole 4, ADR 0044) : changements reçus des téléphones. Gardés dans leur propre fichier
 * (jamais dans les sauvegardes), appliqués **à l'arrêt seulement** (10 km/h au plus, comme la saisie),
 * une seule fois chacun ; au journal, le type seulement, jamais les valeurs.
 */
object PhoneChanges {
    const val FILE = "vera_telephone_changements"
    private const val KEY = "registre"
    private val lock = Any()
    private var book: ChangeBook? = null
    private var watching = false
    private val revision = MutableStateFlow(0)

    /** Change à chaque changement reçu ou réglé (écran « Téléphones associés »). */
    val updates: StateFlow<Int> = revision.asStateFlow()

    /** Côté liaison : enregistre [change], l'applique tout de suite à l'arrêt, et renvoie son état. */
    fun receive(context: Context, change: SyncMessage.Change, from: String? = null): SyncMessage.Ack =
        synchronized(lock) {
            val registry = book(context)
            val ack = registry.receive(change, System.currentTimeMillis(), LocalDate.now(), from)
            save(context, registry)
            if (stopped()) applyPending(context)
            registry.ack(change.id) ?: ack
        }

    /** Applique les changements en attente, dans l'ordre où le téléphone les a faits. */
    fun applyPending(context: Context) = synchronized(lock) {
        val registry = book(context)
        val pending = registry.pending()
        if (pending.isEmpty() || !stopped()) return@synchronized
        pending.forEach { entry ->
            val reason = runCatching { ChangeApply.apply(context, entry) }
                .onFailure { DiagnosticLog.error(Area.TELEPHONE, "Téléphone : changement non appliqué", it) }
                .getOrElse { com.fasosoft.vera.core.sync.ChangeStates.INVALID }
            registry.settle(entry.change.id, reason, System.currentTimeMillis())
            val kind = entry.change.kind.lowercase()
            DiagnosticLog.info(
                Area.TELEPHONE,
                if (reason ==
                    null
                ) {
                    "Téléphone : changement appliqué ($kind)"
                } else {
                    "Téléphone : changement refusé ($kind, $reason)"
                },
            )
        }
        save(context, registry)
    }

    /** v0.80 : téléphone retiré : ses changements en attente sont abandonnés ; renvoie leur nombre. */
    fun abandon(context: Context, pairId: String): Int = synchronized(lock) {
        val registry = book(context)
        val dropped = registry.abandon(pairId, System.currentTimeMillis())
        if (dropped > 0) save(context, registry)
        dropped
    }

    /** Les derniers reçus, du plus récent au plus ancien. */
    fun recent(context: Context, count: Int): List<ChangeEntry> = synchronized(lock) { book(context).recent(count) }

    /** Appelé au démarrage de l'écoute : à chaque arrêt, les changements en attente sont appliqués. */
    fun watch(context: Context) = synchronized(lock) {
        if (watching) return@synchronized
        watching = true
        val app = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            VeraState.speed.map { Typing.allowed(it.speedKmh) }.distinctUntilChanged().filter { it }
                .collect { applyPending(app) }
        }
    }

    private fun stopped() = Typing.allowed(VeraState.speed.value.speedKmh)

    private fun book(context: Context): ChangeBook =
        book ?: ChangeBook.load(prefs(context).getString(KEY, null)).also { book = it }

    private fun save(context: Context, registry: ChangeBook) {
        prefs(context).edit { putString(KEY, registry.save()) }
        revision.value += 1
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
