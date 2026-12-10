package com.fasosoft.vera.feature.assistant

import com.fasosoft.vera.core.nlu.Command
import com.fasosoft.vera.core.nlu.FrenchNumbers
import com.fasosoft.vera.core.nlu.SpokenValues
import com.fasosoft.vera.core.nlu.TextNormalizer
import com.fasosoft.vera.feature.greeting.GreetingBuilder
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Une fête : à date fixe (« 12-25 »), Pâques + n jours (« paques+39 »), ou lunaire ([lune]). */
@Serializable
data class Holiday(
    val nom: String,
    val date: String? = null,
    val lune: List<String> = emptyList(),
    val chome: Boolean,
    val mots: List<String>,
) {
    val lunar: Boolean get() = lune.isNotEmpty()

    /** Prochaine date à partir de [from] (incluse), ou null si la table lunaire est épuisée. */
    fun next(from: LocalDate): LocalDate? = (from.year..from.year + 1).flatMap { year -> listOfNotNull(on(year)) }
        .plus(lune.map(LocalDate::parse))
        .filter { !it.isBefore(from) }
        .minOrNull()

    private fun on(year: Int): LocalDate? {
        val fixed = date?.takeIf { !it.startsWith(EASTER) }
        return fixed?.let { LocalDate.parse("$year-$it") }
            ?: date?.removePrefix("$EASTER+")?.toLongOrNull()?.let { easter(year).plusDays(it) }
    }

    private companion object {
        const val EASTER = "paques"
    }
}

@Serializable
data class DayTable(val fetes: List<Holiday>, val phrases: Map<String, String>)

/**
 * Infos du jour (v0.35) : prochain jour férié du Burkina (loi du 9 janvier 2026 : 11 jours chômés
 * et payés, et des journées de commémoration), compte à rebours jusqu'à une date ou une fête, jour
 * de la semaine d'une date, numéro de la semaine, petits calculs. Les fêtes lunaires sont des dates
 * prévues : la date exacte dépend de la lune.
 */
class DayCommands(private val table: DayTable, private val greetings: GreetingBuilder) {
    val phrases = table.phrases

    fun reply(command: Command, today: LocalDate): String = when (command.argument) {
        "ferie" -> nextHoliday(today)
        "ferie-aujourdhui" -> todayHoliday(today)
        "semaine" -> say("semaine", "n" to today.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR).toString())
        "calcul" -> Arithmetic.say(command.heard, phrases)
        "jour-de" -> SpokenValues.date(command.heard, today)?.let {
            say("jourDe", "date" to dayMonth(it), "jour" to it.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.FRENCH))
        } ?: say("quelleDate")
        else -> countdown(command.heard, today)
    }

    private fun nextHoliday(today: LocalDate): String {
        val (holiday, date) = upcoming(today.plusDays(1)) ?: return say("quelleDate")
        return say(
            if (holiday.lunar) "prochainFerieLune" else "prochainFerie",
            "nom" to holiday.nom,
            "date" to greetings.dateWords(date),
            "jours" to days(today, date),
        )
    }

    private fun todayHoliday(today: LocalDate): String {
        val holiday = table.fetes.firstOrNull { it.next(today) == today }
        val next = upcoming(today.plusDays(1))
        return when {
            holiday?.chome == true -> say("ferieAujourdhui", "nom" to holiday.nom)
            holiday != null -> say("commemorationAujourdhui", "nom" to holiday.nom)
            else -> say(
                "pasFerie",
                "nom" to next?.first?.nom.orEmpty(),
                "date" to next?.second?.let(greetings::dateWords).orEmpty(),
            )
        }
    }

    private fun countdown(heard: String, today: LocalDate): String {
        val said = " ${TextNormalizer.normalize(heard)} "
        val holiday = table.fetes.filter { h -> h.mots.any { said.contains(" ${TextNormalizer.normalize(it)} ") } }
            .mapNotNull { h -> h.next(today)?.let { h to it } }
            .minByOrNull { it.second }
        val date = holiday?.second ?: SpokenValues.date(heard, today)
        return when {
            date == null -> say("quelleDate")
            date == today -> say("aujourdhui")
            date == today.plusDays(1) -> say("demain")
            holiday != null -> say(
                if (holiday.first.lunar) "compteFeteLune" else "compteFete",
                "Nom" to holiday.first.nom.replaceFirstChar { it.uppercaseChar() },
                "date" to greetings.dateWords(date),
                "jours" to days(today, date),
            )
            else -> say("compteDate", "date" to dayMonth(date), "jours" to days(today, date))
        }
    }

    private fun upcoming(from: LocalDate): Pair<Holiday, LocalDate>? = table.fetes.filter { it.chome }
        .mapNotNull { h -> h.next(from)?.let { h to it } }
        .minByOrNull { it.second }

    private fun days(from: LocalDate, to: LocalDate): String {
        val n = ChronoUnit.DAYS.between(from, to)
        return "$n " + (if (n > 1) phrases["jours"] else phrases["jour"])
    }

    private fun dayMonth(date: LocalDate): String =
        greetings.dateWords(date).substringAfter(' ') // « 1er mai », sans le jour de la semaine

    private fun say(key: String, vararg values: Pair<String, String>): String =
        values.fold(phrases.getValue(key)) { text, (field, value) -> text.replace("{$field}", value) }

    companion object {
        private val OPERATIONS = listOf("plus", "moins", "fois", "multiplié", "divisé", "par", "sur")

        /** Noms des fêtes (avec et sans accents) et opérations, pour la reconnaissance vocale. */
        fun vocabulary(): List<String> = table().fetes.flatMap { listOf(it.nom.lowercase(Locale.FRENCH)) + it.mots }
            .flatMap { it.split(' ', '\'') + it }
            .filter { it.length > 1 } + OPERATIONS

        private fun table(): DayTable {
            val stream = checkNotNull(DayTable::class.java.getResourceAsStream("/assistant/jours_fr.json")) {
                "Ressource introuvable : jours_fr.json"
            }
            return Json.decodeFromString(
                DayTable.serializer(),
                stream.bufferedReader(Charsets.UTF_8).use {
                    it.readText()
                },
            )
        }

        fun french(greetings: GreetingBuilder): DayCommands = DayCommands(table(), greetings)
    }
}

/** Dimanche de Pâques (calcul grégorien de Meeus). */
@Suppress("MagicNumber") // constantes de l'algorithme
internal fun easter(year: Int): LocalDate {
    val a = year % 19
    val b = year / 100
    val c = year % 100
    val d = b / 4
    val e = b % 4
    val f = (b + 8) / 25
    val g = (b - f + 1) / 3
    val h = (19 * a + b - d - g + 15) % 30
    val i = c / 4
    val k = c % 4
    val l = (32 + 2 * e + 2 * i - h - k) % 7
    val m = (a + 11 * h + 22 * l) / 451
    val month = (h + l - 7 * m + 114) / 31
    val day = (h + l - 7 * m + 114) % 31 + 1
    return LocalDate.of(year, month, day)
}

/** « combien font douze fois trente » → « 12 fois 30 font 360. » */
internal object Arithmetic {
    private val operators = mapOf(
        "plus" to "plus",
        "moins" to "moins",
        "fois" to "fois",
        "multiplie" to "fois",
        "divise" to "divisé par",
        "sur" to "divisé par",
    )

    fun say(heard: String, phrases: Map<String, String>): String {
        val words = TextNormalizer.normalize(heard).split(' ').filter { it.isNotEmpty() }
        val at = words.indexOfFirst { it in operators }
        val left = lastNumber(words.take(maxOf(at, 0)))
        val right = SpokenValues.firstNumber(words.drop(at + 1).filterNot { it == "par" }.joinToString(" "))
        val op = words.getOrNull(at)?.let(operators::get)
        val result = if (left == null || right == null || op == null) null else compute(left, right, op)
        return when {
            op == "divisé par" && right == 0L -> phrases.getValue("divisionZero")
            result == null -> phrases.getValue("calculIncompris")
            else -> phrases.getValue("calcul").replace("{calcul}", "$left $op $right").replace("{resultat}", result)
        }
    }

    /** Nombre dit juste avant l'opérateur (« combien font douze » → 12). */
    private fun lastNumber(words: List<String>): Long? {
        val tail = words.takeLastWhile(FrenchNumbers::isNumberWord)
        return tail.takeIf { it.isNotEmpty() }?.let { SpokenValues.firstNumber(it.joinToString(" ")) }
    }

    private fun compute(left: Long, right: Long, op: String): String? = when (op) {
        "plus" -> (left + right).toString()
        "moins" -> (left - right).toString()
        "fois" -> (left * right).toString()
        else -> right.takeIf { it != 0L }?.let {
            val value = left.toDouble() / it
            if (value % 1.0 == 0.0) value.toLong().toString() else "%.2f".format(Locale.FRENCH, value).trimEnd('0')
        }
    }
}
