package com.fasosoft.vera.device

import com.fasosoft.vera.core.nlu.TextNormalizer
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.listening.VoiceRecognition
import com.fasosoft.vera.support.DiagnosticLog
import java.util.Locale

/**
 * Répertoire du téléphone relié en Bluetooth (v0.34), tel que le module Bluetooth FYT l'envoie.
 * Gardé en mémoire seulement, effacé quand le téléphone se déconnecte ; jamais écrit ni journalisé
 * (le journal ne donne que le nombre de contacts). Les noms servent à la reconnaissance vocale
 * (« appelle Moussa »).
 */
object PhoneBook {
    data class Contact(val name: String, val number: String)

    private val contacts = linkedMapOf<String, Contact>()
    private var resetOnNextEntry = false
    private var asked = false
    private var watched: Autoradio? = null
    private val digitsOnly = Regex("\\d{3,}")
    private val notDigit = Regex("\\D")

    /** Vrai si un téléphone est relié, faux s'il ne l'est pas, null si l'autoradio ne l'a pas dit. */
    val connected: Boolean?
        get() = Autoradio.current.value(Autoradio.BT, Syu.U_PHONE_STATE)?.let { it in CONNECTED..TALKING }

    val isEmpty: Boolean get() = synchronized(contacts) { contacts.isEmpty() }

    /** Suit le module Bluetooth de [radio] ; appelé une fois, avant la liaison. */
    fun watch(radio: Autoradio) {
        if (watched === radio) return
        watched = radio
        radio.listen { module, code, ints, strings ->
            if (module == Autoradio.BT && code == Syu.U_PHONE_STATE) stateChanged(ints?.firstOrNull())
            if (module == Autoradio.BT && code == Syu.U_BOOK) entry(strings)
        }
    }

    /** Demande le répertoire au téléphone ; il arrive fiche par fiche. */
    fun request(): Boolean = Autoradio.current.cmd(Autoradio.BT, Syu.C_DOWNLOAD_BOOK).also {
        if (it) {
            resetOnNextEntry = true
            asked = true
        }
    }

    /** Contact nommé (« maman », « moussa », « awa ouedraogo »), le plus proche du nom dit, ou null. */
    fun find(said: String): Contact? = matches(said).firstOrNull()

    /** Nom du contact qui a ce numéro (mêmes 8 derniers chiffres), ou null. */
    fun nameFor(number: String): String? {
        val tail = number.filter(Char::isDigit).takeLast(MATCH_DIGITS)
        return synchronized(contacts) { contacts.values.toList() }
            .firstOrNull { tail.isNotEmpty() && it.number.filter(Char::isDigit).endsWith(tail) }?.name
    }

    private fun stateChanged(state: Int?) {
        when {
            state == null -> Unit
            state < CONNECTED -> clear()
            !asked && isEmpty -> request()
        }
    }

    /** Une fiche : un nom et un numéro parmi les chaînes reçues. */
    private fun entry(strings: Array<String?>?) {
        val values = strings.orEmpty().mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }
        val number = values.firstOrNull { it.replace(notDigit, "").matches(digitsOnly) } ?: return
        val name = values.firstOrNull { it != number && !it.all(Char::isDigit) } ?: number
        val size = synchronized(contacts) {
            if (resetOnNextEntry) contacts.clear()
            resetOnNextEntry = false
            // v0.41 : répertoire borné, un nombre anormal de fiches est ignoré
            if (contacts.size < MAX_CONTACTS) contacts["$name|${number.replace(notDigit, "")}"] = Contact(name, number)
            contacts.size
        }
        if (size % LOG_EVERY == 1) DiagnosticLog.info(Area.APP, "Téléphone : répertoire reçu ($size contacts)")
        publish()
    }

    private fun clear() {
        synchronized(contacts) { contacts.clear() }
        asked = false
        publish()
    }

    /**
     * « appelle <nom> » pour chaque contact, dans la grammaire de la reconnaissance vocale ; v0.42 :
     * le nom seul et ses mots aussi, pour répondre à « Qui veux-tu appeler ? ».
     */
    private fun publish() {
        val names = synchronized(contacts) { contacts.values.map { it.name } }
            .map { it.lowercase(Locale.FRENCH).replace(letters, " ").replace(spaces, " ").trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        VoiceRecognition.contactPhrases =
            (names.map { "appelle $it" } + names + names.flatMap { it.split(' ') }.filter { it.length > 1 }).distinct()
    }

    /** v0.42 : tous les contacts qui répondent au nom dit (pour demander lequel), le plus court d'abord. */
    fun matches(said: String): List<Contact> {
        val heard = TextNormalizer.normalize(said)
        val all = synchronized(contacts) { contacts.values.toList() }.map { TextNormalizer.normalize(it.name) to it }
        all.firstOrNull { it.first == heard }?.let { return listOf(it.second) }
        return all.filter { (name, _) -> name.startsWith("$heard ") || name.split(' ').containsAll(heard.split(' ')) }
            .sortedBy { it.first.length }
            .map { it.second }
            .distinctBy { it.name }
    }

    private val letters = Regex("[^\\p{L}0-9 ]")
    private val spaces = Regex("\\s+")
    private const val CONNECTED = 2
    private const val TALKING = 5
    private const val LOG_EVERY = 50
    private const val MATCH_DIGITS = 8
    private const val MAX_CONTACTS = 5_000
}
