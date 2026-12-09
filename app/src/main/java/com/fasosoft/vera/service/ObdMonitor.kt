package com.fasosoft.vera.service

import android.content.Context
import android.os.SystemClock
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.voice.SpeechOutput
import com.fasosoft.vera.feature.obd.CoolantMonitor
import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.feature.obd.ObdClient
import com.fasosoft.vera.feature.obd.ObdSpeech
import com.fasosoft.vera.feature.obd.WifiAddress
import com.fasosoft.vera.obd.BluetoothAccess
import com.fasosoft.vera.obd.ElmLink
import com.fasosoft.vera.support.DiagnosticLog
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
) {
    enum class Request { READ_CODES, CLEAR_CODES }

    private val appContext = context.applicationContext
    private val requests = Channel<Request>(Channel.UNLIMITED)
    private val coolant = CoolantMonitor()
    private val announced = mutableSetOf<String>()
    private var job: Job? = null
    private var current: ObdTarget? = null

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
            else -> job = scope.launch(Dispatchers.IO) { run(wanted) }
        }
    }

    fun request(request: Request) {
        requests.trySend(request)
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    private suspend fun run(target: ObdTarget) {
        while (scope.isActive) {
            VeraState.updateObd { ObdUiState(ObdStatus.CONNECTING) }
            val link = runCatching {
                when (target) {
                    is ObdTarget.Bluetooth -> ElmLink.connectBluetooth(appContext, target.address)
                    is ObdTarget.Wifi -> ElmLink.connectWifi(appContext, target.candidates)
                }
            }.getOrNull()
            if (link != null) {
                try {
                    session(ObdClient(link::send))
                } catch (error: IOException) {
                    // Liaison perdue : on réessaie plus loin
                    DiagnosticLog.warn(Area.OBD, "Liaison perdue : ${error.message}")
                } finally {
                    link.close()
                }
            }
            VeraState.updateObd { ObdUiState(if (link == null) ObdStatus.UNREACHABLE else ObdStatus.NO_CAR) }
            delay(RETRY_MS)
        }
    }

    private suspend fun session(client: ObdClient) {
        if (!client.initialize()) {
            DiagnosticLog.warn(Area.OBD, "Boîtier connecté, la voiture ne répond pas à 0100")
            return
        }
        VeraState.updateObd { ObdUiState(ObdStatus.CONNECTED) }
        readCodes(client)
        var lastCodesAt = SystemClock.elapsedRealtime()
        var silentPolls = 0
        while (scope.isActive && silentPolls < MAX_SILENT_POLLS) {
            val readings = client.readings()
            silentPolls = if (readings.coolantC == null && readings.rpm == null) silentPolls + 1 else 0
            VeraState.updateObd { it.copy(snapshot = it.snapshot.copy(connected = true, readings = readings)) }
            checkCoolant(readings)
            var request = requests.tryReceive().getOrNull()
            if (request == null && SystemClock.elapsedRealtime() - lastCodesAt >= CODES_EVERY_MS) {
                request = Request.READ_CODES
            }
            request?.let {
                if (it == Request.CLEAR_CODES) client.clearCodes()
                readCodes(client)
                lastCodesAt = SystemClock.elapsedRealtime()
            }
            delay(POLL_MS)
        }
    }

    private suspend fun readCodes(client: ObdClient) {
        val stored = client.storedCodes()
        val pending = client.pendingCodes()
        val status = client.status()
        VeraState.updateObd {
            it.copy(
                snapshot = it.snapshot.copy(connected = true, codes = stored, milOn = status?.milOn == true),
                pendingCodes = pending,
            )
        }
        val fresh = stored.orEmpty().filter { it !in announced }
        if (fresh.isNotEmpty()) {
            announced.addAll(fresh)
            say(speech.newCodes(fresh), SpeechOutput.Priority.NORMAL)
        }
        if (stored?.isEmpty() == true) announced.clear()
    }

    private suspend fun checkCoolant(readings: EngineReadings) {
        val temperature = readings.coolantC ?: return
        val event = coolant.onTemperature(temperature, SystemClock.elapsedRealtime())
        if (event is CoolantMonitor.Event.Hot) say(speech.overheating(event.temperatureC), SpeechOutput.Priority.URGENT)
    }

    private suspend fun say(text: String, priority: SpeechOutput.Priority) =
        withContext(Dispatchers.Main) { voice.speak(text, priority) }

    private companion object {
        const val POLL_MS = 5_000L
        const val CODES_EVERY_MS = 5 * 60_000L
        const val RETRY_MS = 30_000L
        const val MAX_SILENT_POLLS = 3
    }
}
