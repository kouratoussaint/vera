package com.fasosoft.vera.mobile.scanner

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.VisibleForTesting
import com.fasosoft.vera.feature.obd.ObdClient
import java.io.IOException

/**
 * Lecture directe d'un boîtier OBD par le téléphone (Vera Mobile 0.9). Un seul fil tient la
 * liaison : il prépare le boîtier, attend la voiture si le contact est coupé, lit les valeurs en
 * continu (une seconde au moins entre deux relevés), les codes à la demande, et écrit
 * l'enregistrement en cours. L'écran suit [status] avec [listen]. Tant qu'il est relié, un service
 * au premier plan garde la lecture même écran éteint ([ScannerService]).
 */
internal object Scanner {
    @VisibleForTesting
    internal var opener: (Context, ScannerTarget) -> Elm = { context, target ->
        if (target.wifi) {
            ElmLink.wifi(context, target.address)
        } else {
            ElmLink.bluetooth(context, target.device ?: throw IOException("Aucun boîtier choisi"))
        }
    }

    @VisibleForTesting
    internal var pollMs = POLL_MS

    private val main = Handler(Looper.getMainLooper())
    private val listeners = mutableListOf<(ScannerStatus) -> Unit>()
    private val work = Work()

    var status = ScannerStatus()
        private set

    /** L'enregistrement en cours, ou null. */
    val recording: RecordingRun? get() = work.run

    /**
     * La liste « Toutes les valeurs » est à l'écran : les autres valeurs sont lues à tour de rôle.
     * Sinon, rien de plus que l'essentiel et les valeurs à enregistrer, pour tenir la cadence.
     */
    var browsing: Boolean
        get() = work.browsing
        set(value) {
            work.browsing = value
        }

    /** Les valeurs qui remplacent une tuile absente (0.11), lues au rythme lent. */
    var tiles: Set<Int>
        get() = work.tiles
        set(value) {
            work.tiles = value
        }

    /** Les valeurs en plus à enregistrer (codes des PID), lues à chaque tour. */
    var recorded: Set<Int>
        get() = work.recorded
        set(value) {
            work.recorded = value
        }

    /** Suivre l'état (aussitôt, puis à chaque changement) ; la fonction rendue arrête le suivi. */
    fun listen(listener: (ScannerStatus) -> Unit): () -> Unit {
        listeners += listener
        listener(status)
        return { listeners -= listener }
    }

    /** Se relier au boîtier choisi ; sans effet si c'est déjà fait. */
    fun connect(context: Context, target: ScannerTarget) {
        if (work.thread != null) return
        val app = context.applicationContext
        if (!target.wifi && target.device == null) {
            publish(ScannerStatus(failure = ScannerFailure.NO_DEVICE, wifi = false))
            return
        }
        work.stop = false
        work.recorded = ScannerPrefs(app).recorded
        publish(ScannerStatus(state = ScannerState.CONNECTING, wifi = target.wifi))
        ScannerService.start(app)
        // Gardé avant le départ : un échec immédiat ne doit pas laisser une référence périmée
        val thread = Thread({ session(app, target) }, "vera-boitier")
        work.thread = thread
        thread.start()
    }

    /** Se détacher du boîtier ; l'enregistrement en cours s'arrête aussi. */
    fun disconnect() {
        work.stop = true
        work.elm?.close()
        work.thread?.interrupt()
    }

    /** Lire les codes défaut au prochain tour. */
    fun readCodes() {
        if (!status.connected) return
        work.codesWanted = true
        publish(status.copy(readingCodes = true, codesFailed = false))
    }

    /** Commencer ou arrêter l'enregistrement des relevés. */
    fun record(context: Context, on: Boolean) {
        val supported = status.supported
        if (on && work.run == null && status.connected) {
            val extras = PidCatalog.all.filter {
                it.code in work.recorded &&
                    (supported.isEmpty() || it.code in supported)
            } + listOfNotNull(ToyotaTank.PID.takeIf { ToyotaTank.CODE in supported })
            val layout = RunColumns(RecordingCsv.columns(supported), extras)
            work.run = RecordingStore.start(context, System.currentTimeMillis(), layout)
        } else if (!on) {
            closeRun()
        }
        publish(if (on) status.copy(autoStopAt = null) else status)
    }

    private fun session(context: Context, target: ScannerTarget) {
        val failure = try {
            work.elm = opener(context, target)
            work.elm?.use { elm ->
                val tap = ValueTap(elm)
                loop(ObdClient(tap::send), tap)
            }
            null
        } catch (_: NoWifiException) {
            ScannerFailure.NO_WIFI
        } catch (_: IOException) {
            if (status.connected) ScannerFailure.LOST else ScannerFailure.UNREACHABLE
        } catch (_: InterruptedException) {
            null
        }
        closeRun()
        work.elm = null
        if (work.thread === Thread.currentThread()) work.thread = null
        val end = ScannerStatus(failure = failure.takeUnless { work.stop }, wifi = target.wifi)
        main.post {
            publish(end)
            ScannerService.stop(context)
        }
    }

    /** Préparer le boîtier, attendre la voiture, puis lire jusqu'à l'arrêt demandé. */
    private fun loop(client: ObdClient, tap: ValueTap) {
        while (!work.stop && !client.initialize()) {
            post { it.copy(state = ScannerState.WAITING_CAR) }
            Thread.sleep(WAIT_CAR_MS)
        }
        val list = CarList(client, tap)
        list.check(first = true)
        var readable = PidCatalog.readable(list.supported)
        var reader = LiveReader(tap, list.supported)
        post { it.copy(supported = list.supported) }
        var cursor = 0
        while (!work.stop) {
            val began = SystemClock.elapsedRealtime()
            // 0.22.1 : liste perdue à la liaison (trajet du 16 déc.) : redemandée de temps en temps
            if (list.check()) {
                readable = PidCatalog.readable(list.supported)
                reader = LiveReader(tap, list.supported)
                post { it.copy(supported = list.supported) }
            }
            tap.cycle()
            if (work.codesWanted) {
                work.codesWanted = false
                val read = readCodes(client)
                post { it.copy(codes = read ?: it.codes, readingCodes = false, codesFailed = read == null) }
            }
            reader.slowExtras = work.tiles
            val readings = reader.read()
            cursor = readExtras(tap, readable, work.recorded, cursor, work.browsing)
            val now = System.currentTimeMillis()
            val values = tap.values
            val live = readings.rpm != null || readings.coolantC != null || readings.speedKmh != null
            val end = if (live) work.run?.write(now, readings, values) else null
            if (end != null && end != RunEnd.KEEP) closeRun()
            post {
                it.copy(
                    state = if (live) ScannerState.LIVE else ScannerState.WAITING_CAR,
                    readings = readings,
                    readAt = now,
                    values = values,
                    autoStopAt = if (end == RunEnd.ENGINE_OFF) now else it.autoStopAt,
                )
            }
            Thread.sleep((pollMs - (SystemClock.elapsedRealtime() - began)).coerceAtLeast(0L))
        }
    }

    /** Fin de l'enregistrement : arrêt demandé, fichier plein ou liaison terminée. */
    private fun closeRun() {
        work.run?.close()
        work.run = null
    }

    private fun post(change: (ScannerStatus) -> ScannerStatus) = main.post { publish(change(status)) }

    private fun publish(next: ScannerStatus) {
        status = next
        listeners.toList().forEach { it(next) }
    }

    /** Ce que partagent l'écran et le fil de lecture. */
    private class Work {
        @Volatile var thread: Thread? = null

        @Volatile var elm: Elm? = null

        @Volatile var stop = false

        @Volatile var codesWanted = false

        @Volatile var run: RecordingRun? = null

        @Volatile var recorded: Set<Int> = emptySet()

        @Volatile var browsing = false

        @Volatile var tiles: Set<Int> = emptySet()
    }

    private const val POLL_MS = 1_000L
    private const val WAIT_CAR_MS = 5_000L
}

/** Codes enregistrés, en attente (sans ceux déjà enregistrés) et voyant moteur ; null si la lecture échoue. */
private fun readCodes(client: ObdClient): CodeRead? {
    val stored = client.storedCodes() ?: return null
    val pending = client.pendingCodes().orEmpty()
    val mil = client.status()?.milOn ?: false
    return CodeRead(stored, pending - stored.toSet(), mil, System.currentTimeMillis())
}

/**
 * La liste des valeurs que la voiture fournit (« 0100 »…), Vera Mobile 0.22.1. Essayée trois fois à la
 * liaison : une réponse perdue la laissait vide pour toute la liaison (trajet du 16 déc. : seuls
 * vitesse, régime, liquide et batterie lus). Encore vide, elle est redemandée toutes les
 * [RETRY_EVERY] lectures. Une fois connue : « une seule réponse » et le réservoir Toyota (0.21).
 */
private class CarList(private val client: ObdClient, private val tap: ValueTap) {
    var supported: Set<Int> = emptySet()
        private set
    private var turn = 0

    /** Vrai si la liste vient d'arriver. */
    fun check(first: Boolean = false): Boolean {
        val due = supported.isEmpty() && (first || ++turn % RETRY_EVERY == 0)
        val obd = if (due) ask() else emptySet()
        if (obd.isNotEmpty()) {
            tap.supported = obd
            tap.probe()
            supported = if (ToyotaTank.read(tap) != null) obd + ToyotaTank.CODE else obd
        }
        return obd.isNotEmpty()
    }

    private fun ask(): Set<Int> {
        var obd = emptySet<Int>()
        repeat(LIST_TRIES) { if (obd.isEmpty()) obd = client.supportedPids() }
        return obd
    }

    private companion object {
        const val LIST_TRIES = 3
        const val RETRY_EVERY = 15
    }
}
