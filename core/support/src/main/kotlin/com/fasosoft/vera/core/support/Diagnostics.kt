package com.fasosoft.vera.core.support

import java.time.Instant
import java.time.format.DateTimeParseException

/** Gravité d'une ligne du journal. */
enum class Level { INFO, WARN, ERROR }

/**
 * Partie de Vera concernée, telle qu'elle apparaît dans le journal ; TELEPHONE (v0.67) : liaison
 * avec Vera Mobile.
 */
enum class Area { APP, VOIX, MICRO, GPS, VITESSE, OBD, SUIVI, MAJ, TELEPHONE }

/** Une ligne du journal de diagnostic (F32). [message] peut tenir sur plusieurs lignes (pile d'appels). */
data class DiagnosticEntry(val time: Instant, val level: Level, val area: Area, val message: String)

/**
 * Format texte du journal : une ligne `date niveau zone message`, et les lignes suivantes d'un
 * même message (pile d'appels d'un plantage) en retrait de quatre espaces.
 */
object DiagnosticFormat {
    private const val INDENT = "    "
    private const val FIELDS = 4
    private const val MESSAGE = 3

    fun format(entry: DiagnosticEntry): String {
        val lines = entry.message.trimEnd().lines()
        val head = "${entry.time} ${entry.level} ${entry.area} ${lines.first()}"
        return (listOf(head) + lines.drop(1).map { INDENT + it }).joinToString("\n")
    }

    /** Relit un journal ; les lignes illisibles sont rattachées au message précédent ou ignorées. */
    fun parse(text: String): List<DiagnosticEntry> {
        val entries = mutableListOf<DiagnosticEntry>()
        text.lines().filter { it.isNotBlank() }.forEach { line ->
            val entry = parseHead(line)
            val last = entries.lastOrNull()
            when {
                entry != null -> entries.add(entry)
                last != null -> entries[entries.lastIndex] =
                    last.copy(message = last.message + "\n" + line.removePrefix(INDENT))
            }
        }
        return entries
    }

    private fun parseHead(line: String): DiagnosticEntry? {
        val parts = line.split(' ', limit = FIELDS)
        if (parts.size < FIELDS || line.startsWith(INDENT)) return null
        val time = try {
            Instant.parse(parts[0])
        } catch (_: DateTimeParseException) {
            null
        }
        val level = Level.entries.firstOrNull { it.name == parts[1] }
        val area = Area.entries.firstOrNull { it.name == parts[2] }
        return if (time != null &&
            level != null &&
            area != null
        ) {
            DiagnosticEntry(time, level, area, parts[MESSAGE])
        } else {
            null
        }
    }
}

/**
 * Masque ce qui pourrait identifier le conducteur ou sa voiture avant que le journal quitte
 * l'appareil : positions GPS, adresses Bluetooth, numéro de série du véhicule, prénom.
 */
object Redactor {
    private val coordinates = Regex("""-?\b\d{1,3}\.\d{4,}\b""")
    private val mac = Regex("""\b(?:[0-9A-Fa-f]{2}:){4}([0-9A-Fa-f]{2}:[0-9A-Fa-f]{2})\b""")
    private val vin = Regex("""\b[A-HJ-NPR-Z0-9]{17}\b""")

    fun clean(text: String, secrets: List<String> = emptyList()): String {
        var result = text
            .replace(coordinates, "[position masquée]")
            .replace(mac) { "XX:XX:XX:XX:${it.groupValues[1].uppercase()}" }
            .replace(vin, "[VIN masqué]")
        secrets.filter { it.length >= MIN_SECRET }.forEach { secret ->
            result = result.replace(secret, "[masqué]", ignoreCase = true)
        }
        return result
    }

    private const val MIN_SECRET = 2
}

/**
 * Garde le journal dans une taille raisonnable : les [max] lignes les plus récentes.
 *
 * v0.82.1 (rapport d'essai du 21 déc. : 2 plantages comptés, aucune pile d'appels dans le journal) :
 * les [CRASHES_KEPT] derniers plantages sont gardés même quand leurs lignes sont plus anciennes.
 */
object LogLimits {
    const val KEEP = 1_000
    const val REWRITE_AT = 1_200
    const val REPORT = 300
    const val CRASHES_KEPT = 5

    /** Début du message d'un plantage, écrit par le gestionnaire de plantage de l'appli. */
    const val CRASH_PREFIX = "Plantage"

    fun isCrash(entry: DiagnosticEntry): Boolean = entry.level == Level.ERROR && entry.message.startsWith(CRASH_PREFIX)

    fun trimmed(entries: List<DiagnosticEntry>, max: Int = KEEP): List<DiagnosticEntry> {
        if (entries.size <= max) return entries
        val older = entries.dropLast(max).filter(::isCrash).takeLast(CRASHES_KEPT)
        return older + entries.takeLast(max)
    }
}

/**
 * Rapport à joindre à un ticket GitHub : état de l'appareil et de Vera, résumé, puis les
 * dernières lignes du journal, le tout nettoyé par [Redactor].
 */
object DiagnosticReport {
    fun build(
        info: List<Pair<String, String>>,
        entries: List<DiagnosticEntry>,
        secrets: List<String> = emptyList(),
        missed: MissedPhrases? = null,
    ): String {
        val recent = entries.takeLast(LogLimits.REPORT)
        val counts = Level.entries.associateWith { level -> entries.count { it.level == level } }
        val text = buildString {
            appendLine("## Journal de diagnostic de Vera")
            appendLine()
            appendLine("| Élément | Valeur |")
            appendLine("| --- | --- |")
            info.forEach { (key, value) -> appendLine("| $key | ${value.replace("|", "/")} |") }
            appendLine()
            appendLine(
                "Résumé : ${counts[Level.ERROR]} erreur(s), ${counts[Level.WARN]} avertissement(s), " +
                    "${entries.size} ligne(s) au total.",
            )
            appendLine()
            missed?.let { appendMissed(it) }
            // v0.82.1 : plantages plus anciens que les dernières lignes, pile d'appels comprise
            val crashes = entries.dropLast(recent.size).filter(LogLimits::isCrash).takeLast(LogLimits.CRASHES_KEPT)
            if (crashes.isNotEmpty()) {
                appendLine("### Derniers plantages")
                appendLine()
                appendLine("```text")
                crashes.forEach { appendLine(DiagnosticFormat.format(it)) }
                appendLine("```")
                appendLine()
            }
            appendLine("### ${recent.size} dernières lignes")
            appendLine()
            appendLine("```text")
            recent.forEach { appendLine(DiagnosticFormat.format(it)) }
            appendLine("```")
        }
        return Redactor.clean(text, secrets)
    }

    /** Suite d'au moins 6 chiffres (un numéro de téléphone dicté), masquée dans les phrases. */
    private val spokenNumber = Regex("""\d(?:[ .-]?\d){5,}""")

    /** v1.1.1 : phrases non comprises gardées sur option, pour ajouter les tournures qui manquent. */
    private fun StringBuilder.appendMissed(missed: MissedPhrases) {
        appendLine("### Phrases non comprises")
        appendLine()
        when {
            !missed.kept -> appendLine(
                "Option « Garder les 20 dernières phrases non comprises » désactivée (Réglages › Diagnostic).",
            )
            missed.phrases.isEmpty() -> appendLine("Aucune phrase non comprise gardée pour l'instant.")
            else -> {
                appendLine("${missed.phrases.size} dernière(s), la plus récente en premier :")
                appendLine()
                missed.phrases.forEach {
                    appendLine("- « ${it.replace("\n", " ").replace(spokenNumber, "[numéro masqué]")} »")
                }
            }
        }
        appendLine()
    }
}

/** v1.1.1 : phrases non comprises pour le rapport ; [kept] faux quand l'option est désactivée. */
data class MissedPhrases(val kept: Boolean, val phrases: List<String> = emptyList())
