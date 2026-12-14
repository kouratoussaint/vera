package com.fasosoft.vera.mobile.scanner

import com.fasosoft.vera.feature.obd.EngineReadings

/** Où en est la liaison avec le boîtier. */
internal enum class ScannerState {
    /** Pas relié. */
    IDLE,

    /** Connexion au boîtier en cours. */
    CONNECTING,

    /** Boîtier relié, mais la voiture ne répond pas (contact coupé). */
    WAITING_CAR,

    /** Valeurs lues en continu. */
    LIVE,
}

/** Pourquoi la liaison s'est arrêtée toute seule. */
internal enum class ScannerFailure {
    /** Wi-Fi : le téléphone n'est relié à aucun Wi-Fi. */
    NO_WIFI,

    /** Le boîtier ne répond pas à cette adresse ou n'accepte pas la liaison (déjà pris par Vera ?). */
    UNREACHABLE,

    /** Bluetooth : aucun boîtier choisi. */
    NO_DEVICE,

    /** Liaison perdue en cours de lecture. */
    LOST,
}

/** Codes défaut lus à la demande : enregistrés, en attente, voyant moteur. */
internal data class CodeRead(val stored: List<String>, val pending: List<String>, val milOn: Boolean, val at: Long)

/** Tout ce que l'écran du boîtier montre, publié sur le fil principal. */
internal data class ScannerStatus(
    val state: ScannerState = ScannerState.IDLE,
    val failure: ScannerFailure? = null,
    val readings: EngineReadings? = null,
    val readAt: Long? = null,
    val codes: CodeRead? = null,
    val readingCodes: Boolean = false,
    val codesFailed: Boolean = false,
    val wifi: Boolean = true,
    /** Toutes les valeurs décodées (code du PID → valeur), la dernière lue pour chacune (0.10). */
    val values: Map<Int, Double> = emptyMap(),
    /** Les PID que la voiture dit fournir. */
    val supported: Set<Int> = emptySet(),
    /** Heure où l'enregistrement s'est arrêté tout seul, moteur coupé depuis une minute (0.11). */
    val autoStopAt: Long? = null,
) {
    val connected: Boolean get() = state == ScannerState.WAITING_CAR || state == ScannerState.LIVE
}
