package com.fasosoft.vera.service

import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.voice.AudioChannel
import com.fasosoft.vera.core.voice.VoiceStatus
import com.fasosoft.vera.support.DiagnosticLog

/** Changements d'état notés au journal de diagnostic : seulement les transitions, jamais chaque mesure. */
internal object StateLog {
    fun voice(status: VoiceStatus, engine: String?) = when (status) {
        VoiceStatus.READY -> DiagnosticLog.info(Area.VOIX, "Voix prête (moteur ${engine ?: "inconnu"})")
        VoiceStatus.STARTING -> DiagnosticLog.info(Area.VOIX, "Démarrage de la voix")
        VoiceStatus.MISSING_FRENCH_VOICE -> DiagnosticLog.warn(
            Area.VOIX,
            "Voix française absente (moteur ${engine ?: "inconnu"})",
        )
        VoiceStatus.NO_ENGINE -> DiagnosticLog.error(Area.VOIX, "Aucun moteur de synthèse vocale")
    }

    fun audioChannel(channel: AudioChannel) = DiagnosticLog.info(Area.VOIX, "Canal audio : $channel")

    fun gps(status: GpsStatus) = when (status) {
        GpsStatus.OK -> DiagnosticLog.info(Area.GPS, "Signal GPS reçu")
        GpsStatus.SEARCHING -> DiagnosticLog.info(Area.GPS, "Recherche du signal GPS")
        GpsStatus.DISABLED -> DiagnosticLog.warn(Area.GPS, "GPS désactivé")
        GpsStatus.NO_PERMISSION -> DiagnosticLog.warn(Area.GPS, "Localisation non autorisée")
    }

    fun obdStatus(status: ObdStatus) = when (status) {
        ObdStatus.UNREACHABLE, ObdStatus.NO_CAR, ObdStatus.NO_PERMISSION ->
            DiagnosticLog.warn(Area.OBD, "Liaison OBD : $status")
        else -> DiagnosticLog.info(Area.OBD, "Liaison OBD : $status")
    }

    fun obdCodes(codes: List<String>?) {
        codes?.let {
            DiagnosticLog.info(
                Area.OBD,
                if (it.isEmpty()) "Aucun code défaut" else "Codes défaut : ${it.joinToString()}",
            )
        }
    }

    fun listening(state: ListeningState) {
        when (state) {
            // Grammaire restreinte aux commandes connues : le texte entendu ne contient que ces mots
            is ListeningState.Heard -> DiagnosticLog.info(Area.MICRO, "Entendu : « ${state.text} »")
            ListeningState.Nothing -> DiagnosticLog.info(Area.MICRO, "Rien entendu")
            ListeningState.Error -> DiagnosticLog.warn(
                Area.MICRO,
                "Écoute impossible : micro occupé ou modèle vocal non chargé",
            )
            ListeningState.NeedsMicrophone -> DiagnosticLog.warn(Area.MICRO, "Micro non autorisé")
            else -> Unit
        }
    }

    fun wakeWord(detected: Boolean) = if (detected) {
        DiagnosticLog.info(Area.MICRO, "Mot de réveil entendu")
    } else {
        DiagnosticLog.warn(Area.MICRO, "Écoute du mot de réveil interrompue, nouvel essai dans 10 s")
    }
}
