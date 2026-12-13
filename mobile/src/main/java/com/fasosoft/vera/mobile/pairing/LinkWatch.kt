package com.fasosoft.vera.mobile.pairing

import androidx.activity.ComponentActivity
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.lifecycleScope
import com.fasosoft.vera.core.sync.PairingCode
import com.fasosoft.vera.core.sync.SyncMessage
import com.fasosoft.vera.mobile.AppPrefs
import com.fasosoft.vera.mobile.BluetoothAccess
import com.fasosoft.vera.mobile.BluetoothSwitch
import com.fasosoft.vera.mobile.PairingStore
import com.fasosoft.vera.mobile.backup.BackupStore
import com.fasosoft.vera.mobile.changes.ChangeQueue
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.reminders.Reminders
import java.io.IOException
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

    /** Le Bluetooth du téléphone est désactivé (0.8) : « Activer le Bluetooth ». */
    BLUETOOTH_OFF,
    ;

    companion object {
        /** État après une vérification : [asked] si l'utilisateur l'a demandée (« Réessayer »). */
        internal fun after(problem: Problem?, asked: Boolean): LinkState = when (problem) {
            null -> REACHED
            Problem.UNKNOWN -> FORGOTTEN
            Problem.VERSION -> OUTDATED
            Problem.BLUETOOTH_OFF -> BLUETOOTH_OFF
            else -> if (asked) STILL_OUT else OUT_OF_RANGE
        }
    }
}

/**
 * Relie le téléphone à la Vera associée et copie ses données (protocole 3) : à l'ouverture de
 * l'appli, puis à chaque « Réessayer » ou « Synchroniser », et quand le Bluetooth est réactivé (0.8). Les écrans suivent l'état avec [observe] ; [fresh]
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

    /** Changements que Vera vient d'appliquer, à la dernière synchronisation. */
    var lastApplied = 0
        private set

    /** Appelé quand une synchronisation a apporté des données nouvelles ou des réponses de Vera. */
    internal var onData: (() -> Unit)? = null
    private val access = BluetoothAccess(activity) { publish(LinkState.OUT_OF_RANGE) }
    private val bluetooth = BluetoothSwitch(activity)

    /** « Activer le Bluetooth » demandé : la liaison qui suit l'allumage compte comme demandée. */
    private var waking = false

    init {
        bluetooth.watch(::bluetoothChanged)
    }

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
            // D'abord ce qui se règle d'un geste : le Bluetooth désactivé
            BluetoothSwitch.off(activity) -> publish(LinkState.BLUETOOTH_OFF)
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
            val outcome = withContext(Dispatchers.IO) { sync(code, asked) }
            running = false
            lastApplied = outcome.applied
            val off = outcome.problem != null && BluetoothSwitch.off(activity)
            publish(if (off) LinkState.BLUETOOTH_OFF else LinkState.after(outcome.problem, asked))
            if (outcome.changed || outcome.acks.isNotEmpty()) onData?.invoke()
        }
    }

    /** « Activer le Bluetooth » : la fenêtre d'Android ; une fois activé, Vera est cherchée aussitôt. */
    fun turnOnBluetooth() = access.then {
        waking = true
        bluetooth.turnOn { on ->
            if (on) bluetoothChanged(true) else waking = false
        }
    }

    /** Bluetooth désactivé : on le dit ; réactivé : on cherche Vera (sauf liaison déjà en cours). */
    private fun bluetoothChanged(on: Boolean) {
        when {
            !on -> if (!running) publish(LinkState.BLUETOOTH_OFF)
            state == LinkState.BLUETOOTH_OFF -> {
                val asked = waking
                waking = false
                check(asked)
            }
        }
    }

    /**
     * Rend la sauvegarde gardée à Vera (protocole 5). [done] reçoit le problème de liaison, ou la
     * réponse de Vera (`backupStored`).
     */
    internal fun restore(done: (Problem?, SyncMessage.BackupStored?) -> Unit) {
        val code = PairingStore.load(activity)
        val saved = BackupStore.latest(activity)
        if (code == null || saved == null) {
            done(Problem.UNKNOWN, null)
            return
        }
        access.then {
            activity.lifecycleScope.launch {
                val (problem, stored) = withContext(Dispatchers.IO) {
                    PairingSession(activity).restore(code, saved.name, saved.file.readBytes())
                }
                done(problem, stored)
            }
        }
    }

    /** Hors du fil principal : copie des données, puis la copie gardée est remplacée. */
    private fun sync(code: PairingCode, asked: Boolean): SyncOutcome {
        val copy = CopyStore.working(activity)
        val prefs = AppPrefs(activity)
        val now = System.currentTimeMillis()
        val backup = if (prefs.backup) BackupStore.request(activity, now, asked) else null
        val ask = SyncAsk(prefs.places, ChangeQueue.open(activity).map { it.change }, backup)
        val outcome = PairingSession(activity).sync(code, copy, ask)
        if (outcome.problem != null) return outcome
        return try {
            val applied = ChangeQueue.settle(activity, outcome.acks)
            CopyStore.replace(activity, copy, now)
            outcome.backup?.let { BackupStore.store(activity, it, now) }
            Reminders.run(activity)
            outcome.copy(applied = applied)
        } catch (_: IOException) {
            SyncOutcome(Problem.LOST, changed = false)
        }
    }

    @VisibleForTesting
    internal fun publish(next: LinkState) {
        state = next
        listeners.toList().forEach { it(next, true) }
    }
}
