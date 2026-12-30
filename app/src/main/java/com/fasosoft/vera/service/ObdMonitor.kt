package com.fasosoft.vera.service

import android.content.Context
import android.os.SystemClock
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.voice.SpeechOutput
import com.fasosoft.vera.data.followup.setOdometer
import com.fasosoft.vera.feature.obd.ConsumptionWindow
import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.feature.obd.EngineWatch
import com.fasosoft.vera.feature.obd.ObdClient
import com.fasosoft.vera.feature.obd.ObdSpeech
import com.fasosoft.vera.feature.obd.WifiAddress
import com.fasosoft.vera.obd.BluetoothAccess
import com.fasosoft.vera.obd.ElmLink
import com.fasosoft.vera.obd.WifiKeeper
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.vehicle.VehicleReader
import com.fasosoft.vera.vehicle.VehicleRecognizer
import com.fasosoft.vera.vehicle.VehicleState
import java.io.IOException
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val OBD_RETRY_MS = 30_000L
private const val OBD_MILLIS = 1_000L

/** Boîtier choisi : Bluetooth (adresse de l'appareil associé) ou Wi-Fi (adresses à essayer). */
sealed interface ObdTarget {
    data class Bluetooth(val address: String) : ObdTarget

    data class Wifi(val candidates: List<WifiAddress>) : ObdTarget
}

/**
 * Lit le moteur par le boîtier OBD-II (F11) : température, régime, batterie toutes les
 * [POLL_MS], codes défaut à la connexion puis toutes les [CODES_EVERY_MS]. Annonce les nouveaux
 * codes et la surchauffe ; se reconnecte seul si le boîtier ou la voiture ne répond plus.
 */
class ObdMonitor(
    context: Context,
    private val scope: CoroutineScope,
    private val speech: ObdSpeech,
    private val voice: SpeechOutput,
    /** Problèmes du véhicule (surchauffe, batterie, nouveaux codes) : précédés du signal « problème » (v0.16). */
    private val alarm: SpeechOutput,
    /** Chaque relevé du moteur, sur le fil principal : vitesse en renfort du GPS, régime pour l'éco-conduite. */
    private val onReadings: (EngineReadings) -> Unit,
) {
    enum class Request { READ_CODES, CLEAR_CODES, READ_VEHICLE }

    private val appContext = context.applicationContext
    private val requests = Channel<Request>(Channel.UNLIMITED)
    private val watch = EngineWatch()
    private val consumption = ConsumptionWindow()
    private val announced = mutableSetOf<String>()
    private var job: Job? = null
    private var current: ObdTarget? = null

    /** Faux si la voiture branchée n'est pas le véhicule actif : sa fiche et son compteur restent intacts. */
    @Volatile
    private var known = true

    /** Applique les réglages ; relance la liaison seulement si le boîtier a changé. */
    fun configure(enabled: Boolean, target: ObdTarget?) {
        val wanted = target?.takeIf { enabled }
        if (wanted == current && job?.isActive == true) return
        job?.cancel()
        current = wanted
        job = null
        when {
            !enabled -> VeraState.updateObd { ObdUiState(ObdStatus.OFF) }
            wanted == null -> VeraState.updateObd { ObdUiState(ObdStatus.NOT_CONFIGURED) }
            wanted is ObdTarget.Bluetooth && !BluetoothAccess.granted(appContext) ->
                VeraState.updateObd { ObdUiState(ObdStatus.NO_PERMISSION) }
            else -> {
                // v0.74 : boîtier en Wi-Fi → Wi-Fi tenu éveillé, Vera Mobile envoie par tranches espacées
                val keeper = if (wanted is ObdTarget.Wifi) WifiKeeper.hold(appContext) else null
                job = scope.launch(Dispatchers.IO) { run(wanted) }.apply { invokeOnCompletion { keeper?.close() } }
            }
        }
    }

    fun request(request: Request) {
        requests.trySend(request)
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    /** Litres mesurés par l'OBD depuis le début du trajet, sans remise à zéro (accueil). */
    val tripLitersSoFar: Double? get() = watch.litersSoFar

    /** Litres consommés depuis le dernier bilan de trajet, mesurés par l'OBD (F26). */
    fun takeTripLiters(): Double? = watch.takeLiters()

    /**
     * v0.82.1 (rapport d'essai du 21 déc. : 365 avertissements, presque tous des nouveaux essais
     * moteur coupé, qui chassaient du journal les lignes utiles) : dans une série d'essais sans
     * réponse, seul le premier est noté ; l'état reste « sans voiture » ou « injoignable » entre deux
     * essais, et le retour de la voiture est noté avec le nombre d'essais.
     */
    private suspend fun run(target: ObdTarget) {
        var failures = 0
        while (scope.isActive) {
            val quiet = failures > 0
            if (!quiet) VeraState.updateObd { ObdUiState(ObdStatus.CONNECTING) }
            val link = runCatching {
                when (target) {
                    is ObdTarget.Bluetooth -> ElmLink.connectBluetooth(appContext, target.address)
                    is ObdTarget.Wifi -> ElmLink.connectWifi(appContext, target.candidates, log = !quiet)
                }
            }.getOrNull()
            var answered = false
            if (link != null) {
                try {
                    session(ObdClient(link::send), failures) { answered = true }
                } catch (error: IOException) {
                    // Liaison perdue : on réessaie plus loin
                    DiagnosticLog.warn(Area.OBD, "Liaison perdue : ${error.message}")
                } finally {
                    link.close()
                    watch.pause()
                    consumption.reset()
                }
            }
            failures = if (answered) 0 else failures + 1
            VeraState.updateObd { ObdUiState(if (link == null) ObdStatus.UNREACHABLE else ObdStatus.NO_CAR) }
            delay(RETRY_MS)
        }
    }

    /**
     * Relevés tant que la voiture répond ; [failures] : essais sans réponse juste avant celui-ci ;
     * [onAnswered] : la voiture a répondu à 0100.
     */
    private suspend fun session(client: ObdClient, failures: Int, onAnswered: () -> Unit) {
        val answered = client.initialize()
        logAnswer(answered, failures)
        if (!answered) return
        onAnswered()
        VeraState.updateObd { ObdUiState(ObdStatus.CONNECTED) }
        known = VehicleRecognizer.recognize(client, appContext) { say(it, SpeechOutput.Priority.NORMAL) }
        // Premier branchement : la fiche du véhicule se remplit toute seule (F15)
        val supported = if (known && VehicleState.vehicle.value == null) {
            VehicleReader.read(client)
        } else {
            client.supportedPids()
        }
        readCodes(client, supported)
        var lastCodesAt = SystemClock.elapsedRealtime()
        var silentPolls = 0
        while (scope.isActive && silentPolls < MAX_SILENT_POLLS) {
            val readings = client.readings(supported).windowedBy(consumption, SystemClock.elapsedRealtime())
            silentPolls = if (readings.coolantC == null && readings.rpm == null) silentPolls + 1 else 0
            VeraState.updateObd { it.withReadings(readings) }
            withContext(Dispatchers.Main) { onReadings(readings) }
            watch.onReadings(readings, SystemClock.elapsedRealtime()).forEach { alert -> say(alert) }
            var request = requests.tryReceive().getOrNull()
            if (request == null && SystemClock.elapsedRealtime() - lastCodesAt >= CODES_EVERY_MS) {
                request = Request.READ_CODES
            }
            if (request != null && handle(request, client, supported)) lastCodesAt = SystemClock.elapsedRealtime()
            delay(POLL_MS)
        }
    }

    /** Traite une demande de l'écran ; renvoie `true` si les codes ont été relus. */
    private suspend fun handle(request: Request, client: ObdClient, supported: Set<Int>): Boolean {
        if (request == Request.READ_VEHICLE) {
            // Lecture demandée depuis l'écran : la voiture branchée devient celle du véhicule actif
            VehicleReader.read(client)
            known = true
            return false
        }
        if (request == Request.CLEAR_CODES) client.clearCodes()
        readCodes(client, supported)
        return true
    }

    /** Codes défaut, et compteur de la voiture quand elle le fournit (F18). */
    private suspend fun readCodes(client: ObdClient, supported: Set<Int>) {
        if (known && PID_ODOMETER in supported) {
            client.odometerKm()?.let { km ->
                withContext(Dispatchers.Main) { VeraState.followUp.setOdometer(km, LocalDate.now()) }
            }
        }
        val stored = client.storedCodes()
        val pending = client.pendingCodes()
        val status = client.status()
        VeraState.updateObd {
            it.copy(
                snapshot = it.snapshot.copy(connected = true, codes = stored, milOn = status?.milOn == true),
                pendingCodes = pending,
                readiness = status?.readiness.orEmpty(),
            )
        }
        val fresh = stored.orEmpty().filter { it !in announced }
        if (fresh.isNotEmpty()) {
            announced.addAll(fresh)
            say(speech.newCodes(fresh), SpeechOutput.Priority.NORMAL, problem = true)
        }
        if (stored?.isEmpty() == true) announced.clear()
    }

    private suspend fun say(alert: EngineWatch.Alert) = when (alert) {
        is EngineWatch.Alert.Overheating -> say(
            speech.overheating(alert.temperatureC),
            SpeechOutput.Priority.URGENT,
            problem = true,
        )
        is EngineWatch.Alert.Battery -> say(
            speech.battery(alert.volts, alert.rpm, connected = true),
            SpeechOutput.Priority.NORMAL,
            problem = true,
        )
    }

    /** [problem] : un problème du véhicule, précédé de son signal. */
    private suspend fun say(text: String, priority: SpeechOutput.Priority, problem: Boolean = false) =
        withContext(Dispatchers.Main) { (if (problem) alarm else voice).speak(text, priority) }

    private companion object {
        const val POLL_MS = 5_000L
        const val CODES_EVERY_MS = 5 * 60_000L
        const val RETRY_MS = OBD_RETRY_MS
        const val MAX_SILENT_POLLS = 3
        const val PID_ODOMETER = 0xA6
    }
}

/** v0.82.1 : premier essai sans réponse et retour de la voiture, une ligne chacun au journal. */
private fun logAnswer(answered: Boolean, failures: Int) {
    when {
        answered && failures > 0 ->
            DiagnosticLog.info(Area.OBD, "La voiture répond de nouveau, après $failures essai(s)")
        !answered && failures == 0 -> DiagnosticLog.warn(
            Area.OBD,
            "Boîtier connecté, la voiture ne répond pas à 0100 (moteur coupé ?) ; " +
                "nouvel essai toutes les ${OBD_RETRY_MS / OBD_MILLIS} s, noté au retour de la voiture",
        )
    }
}

/**
 * v1.1.0 : consommation aux 100 km lissée sur les dernières secondes ([ConsumptionWindow]). Au
 * journal, une ligne par liaison quand le calcul d'avant aurait dépassé 100 L/100, avec le débit
 * et la vitesse du moment, pour comparer avec ce que voit le conducteur.
 */
private fun EngineReadings.windowedBy(window: ConsumptionWindow, nowMs: Long): EngineReadings {
    val raw = rawL100
    if (raw != null && raw > PEAK_L100 && !window.peakNoted) {
        window.peakNoted = true
        DiagnosticLog.info(
            Area.OBD,
            "Consommation : l'ancien calcul aurait affiché ${raw.roundToInt()} L/100 " +
                "(${"%.1f".format(Locale.FRENCH, fuelRateLh)} L/h à $speedKmh km/h) ; affichage lissé sur 30 s",
        )
    }
    return copy(windowL100 = window.add(fuelRateLh, speedKmh, nowMs), windowed = true)
}

private const val PEAK_L100 = 100.0
