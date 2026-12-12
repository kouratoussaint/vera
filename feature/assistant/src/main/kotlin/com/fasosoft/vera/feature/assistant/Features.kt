package com.fasosoft.vera.feature.assistant

import com.fasosoft.vera.core.nlu.Command
import com.fasosoft.vera.core.nlu.Intent
import com.fasosoft.vera.core.nlu.SpokenValues
import com.fasosoft.vera.feature.followup.DeadlineStatus
import com.fasosoft.vera.feature.followup.FollowUpPlanner
import com.fasosoft.vera.feature.followup.FuelSpeech
import com.fasosoft.vera.feature.followup.FuelStats
import com.fasosoft.vera.feature.followup.TaskStatus
import com.fasosoft.vera.feature.followup.TripEntry
import com.fasosoft.vera.feature.greeting.GreetingBuilder
import com.fasosoft.vera.feature.speed.Typing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.absoluteValue
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Les fonctions de l'appli à la voix (v0.27) : échéances (« quand expire mon assurance »),
 * prochain entretien d'une pièce, ouverture des écrans, réglages, bilans et aide de l'écran
 * ouvert. Sans Android : l'appli exécute les actions ([AssistantReply.Action.OpenScreen],
 * [AssistantReply.Action.ChangeSetting]).
 */
internal class Features(private val phrases: FeaturePhrases, private val greetings: GreetingBuilder) {
    private val reviews = FeatureReviews(phrases, greetings)
    private val entries = FeatureEntries(phrases, greetings)

    /** Réponse, ou null pour l'aide générale (« aide » sans « ici ») que donne [Assistant]. */
    fun reply(command: Command, context: AssistantContext): AssistantReply? = when (command.intent) {
        Intent.DEADLINE -> AssistantReply(deadlines(command.argument, context))
        Intent.TASK -> AssistantReply(task(command.argument, context))
        Intent.SCREEN -> screen(command.argument, context)
        Intent.SETTING -> setting(command.argument)
        Intent.SHARE -> phrases.envois[command.argument]?.let {
            AssistantReply(it, AssistantReply.Action.Share(command.argument.orEmpty()))
        } ?: AssistantReply(phrases.aideGenerale)
        Intent.REVIEW -> AssistantReply(reviews.review(command.argument, context))
        Intent.DEADLINE_SET, Intent.FUEL_ADD, Intent.TRIP_PURPOSE -> entries.reply(command, context)
        else -> if (command.argument ==
            HELP_HERE
        ) {
            AssistantReply(phrases.aideIci[context.screen] ?: phrases.aideGenerale)
        } else {
            null
        }
    }

    /** Une échéance (« assurance »), ou toutes celles dont la date est connue. */
    private fun deadlines(id: String?, context: AssistantContext): String {
        val all = FollowUpPlanner.deadlines(context.followUp, context.now.toLocalDate())
        val chosen = if (id == null) all.filter { it.deadline.dueDate != null } else all.filter { it.deadline.id == id }
        return chosen.takeIf { it.isNotEmpty() }?.joinToString(" ") { deadline(it) } ?: phrases.echeancesAucune
    }

    private fun deadline(status: DeadlineStatus): String {
        val quoi = status.deadline.spoken
        val days = status.remainingDays
        val date = status.deadline.dueDate
        val sentence = when {
            days == null || date == null -> phrases.echeanceInconnue
            days < 0 -> phrases.echeanceExpiree.replace(
                "{jours}",
                phrases.dayCount(days),
            ).replace("{date}", dateWords(date))
            days == 0L -> phrases.echeanceAujourdhui
            else -> phrases.echeanceDans.replace("{jours}", phrases.dayCount(days)).replace("{date}", dateWords(date))
        }
        return capitalized(sentence.replace("{quoi}", quoi))
    }

    private fun task(id: String?, context: AssistantContext): String {
        val today = context.now.toLocalDate()
        val task = id?.let(context.followUp::task) ?: return phrases.entretienAbsent
        val status = FollowUpPlanner.status(task, context.followUp.odometer.estimateKm, today)
        return capitalized(taskSentence(status).replace("{quoi}", task.spoken))
    }

    private fun taskSentence(status: TaskStatus): String {
        val km = status.remainingKm
        val days = status.remainingDays
        val dueKm = status.task.dueKm
        val dueDate = status.task.dueDate
        return when {
            km != null && dueKm != null && (days == null || status.drivenByKm) ->
                (if (km < 0) phrases.entretienKmRetard else phrases.entretienKm)
                    .replace("{reste}", thousands(km.absoluteValue))
                    .replace("{cible}", thousands(dueKm))
            days != null && dueDate != null ->
                (if (days < 0) phrases.entretienDateRetard else phrases.entretienDate)
                    .replace("{jours}", phrases.dayCount(days))
                    .replace("{date}", dateWords(dueDate))
            else -> phrases.entretienInconnu
        }
    }

    private fun screen(id: String?, context: AssistantContext): AssistantReply {
        // v0.69 : association d'un téléphone à l'arrêt seulement
        val name = phrases.ecrans[id]
        return when {
            name == null -> AssistantReply(phrases.aideGenerale)
            id == PAIR_PHONE && !Typing.allowed(context.speedKmh) -> AssistantReply(phrases.associerArret)
            else -> AssistantReply(
                phrases.ouvre.replace("{ecran}", name),
                AssistantReply.Action.OpenScreen(id.orEmpty()),
            )
        }
    }

    private fun setting(id: String?): AssistantReply {
        val confirmation = phrases.reglages[id] ?: return AssistantReply(phrases.aideGenerale)
        return AssistantReply(confirmation, AssistantReply.Action.ChangeSetting(id.orEmpty()))
    }

    private fun dateWords(date: LocalDate) = greetings.dateWords(date)

    private companion object {
        const val PAIR_PHONE = "associer-telephone"
        const val HELP_HERE = "ici"
    }
}

/** Saisies à la voix (v0.28) : date d'une échéance, plein de carburant. */
internal class FeatureEntries(private val phrases: FeaturePhrases, private val greetings: GreetingBuilder) {
    fun reply(command: Command, context: AssistantContext): AssistantReply = when (command.intent) {
        Intent.DEADLINE_SET -> deadline(command, context)
        Intent.TRIP_PURPOSE -> purpose(command.argument, context)
        else -> fuel(command, context)
    }

    /** v0.29 : « ce trajet était pro » marque le dernier trajet du carnet. */
    private fun purpose(argument: String?, context: AssistantContext): AssistantReply {
        if (context.trips.isEmpty()) return AssistantReply(phrases.aucunTrajet)
        val pro = argument == "pro"
        return AssistantReply(
            if (pro) phrases.trajetPro else phrases.trajetPerso,
            AssistantReply.Action.SetTripPurpose(if (pro) "PRO" else "PERSO"),
        )
    }

    private fun deadline(command: Command, context: AssistantContext): AssistantReply {
        val deadline = context.followUp.deadlines.firstOrNull { it.id == command.argument }
        val date = SpokenValues.date(command.heard, context.now.toLocalDate())
        if (deadline == null || date == null) return AssistantReply(phrases.echeanceDateIncomprise)
        val text = phrases.echeanceNotee.replace("{quoi}", deadline.spoken).replace("{date}", greetings.dateWords(date))
        return AssistantReply(capitalized(text), AssistantReply.Action.SetDeadline(deadline.id, date))
    }

    private fun fuel(command: Command, context: AssistantContext): AssistantReply {
        val liters = SpokenValues.numberBefore(command.heard, LITERS)?.takeIf { it in 1..MAX_LITERS }
        val km = context.followUp.odometer.estimateKm
        return when {
            liters == null -> AssistantReply(phrases.pleinLitresIncompris)
            km == null -> AssistantReply(phrases.pleinSansCompteur)
            else -> fill(
                liters,
                km,
                SpokenValues.numberBefore(command.heard, FRANCS)?.takeIf {
                    it in 1..MAX_AMOUNT
                }?.toInt(),
            )
        }
    }

    private fun fill(liters: Long, km: Int, amount: Int?): AssistantReply {
        val text = phrases.pleinNote
            .replace("{litres}", liters.toString())
            .replace("{montant}", amount?.let { phrases.pleinMontant.replace("{montant}", thousands(it)) }.orEmpty())
            .replace("{km}", thousands(km))
        return AssistantReply(text, AssistantReply.Action.AddFuel(liters.toDouble(), amount, km))
    }

    private companion object {
        val LITERS = setOf("litre", "litres")
        val FRANCS = setOf("franc", "francs", "fcfa", "cfa")
        const val MAX_LITERS = 300L
        const val MAX_AMOUNT = 2_000_000L
    }
}

/** Bilans à la voix (v0.27) : autonomie, dernier trajet, trajets du jour, échéances du mois. */
internal class FeatureReviews(private val phrases: FeaturePhrases, private val greetings: GreetingBuilder) {
    fun review(topic: String?, context: AssistantContext): String = when (topic) {
        "autonomie" -> range(context)
        "dernier-trajet" -> lastTrip(context)
        "aujourdhui" -> today(context)
        else -> month(context)
    }

    private fun range(context: AssistantContext): String {
        val percent = context.obd.readings?.fuelLevelPercent?.takeIf { context.obd.connected }
            ?: return phrases.autonomieInconnue
        val average = FuelStats.summary(context.followUp.fuel, context.now.toLocalDate()).average
        val tank = context.tankLiters
        val km = if (tank != null && average != null && average > 0) {
            (percent / PERCENT * tank / average * HUNDRED_KM).roundToInt()
        } else {
            null
        }
        val text = if (km != null) phrases.autonomie.replace("{km}", thousands(km)) else phrases.autonomieSansKm
        return text.replace("{pourcent}", percent.toString())
    }

    private fun lastTrip(context: AssistantContext): String {
        val trip = context.trips.maxWithOrNull(compareBy<TripEntry> { it.date }.thenBy { it.start })
            ?: return phrases.aucunTrajet
        val today = context.now.toLocalDate()
        val quand = when (trip.date) {
            today -> phrases.aujourdhuiMot
            today.minusDays(1) -> phrases.hierMot
            else -> phrases.leDate.replace("{date}", greetings.dateWords(trip.date))
        }
        return phrases.dernierTrajet
            .replace("{quand}", quand)
            .replace("{heure}", trip.start.format(HOUR))
            .replace("{km}", kilometers(trip.km))
            .replace("{duree}", hoursAndMinutes(trip.minutes))
    }

    private fun today(context: AssistantContext): String {
        val trips = context.trips.filter { it.date == context.now.toLocalDate() }
        if (trips.isEmpty()) return phrases.aujourdhuiAucun
        val count = if (trips.size == 1) "1 trajet" else "${trips.size} trajets"
        return phrases.aujourdhuiBilan
            .replace("{n}", count)
            .replace("{km}", kilometers(trips.sumOf { it.km }))
            .replace("{duree}", hoursAndMinutes(trips.sumOf { it.minutes }))
    }

    /** Échéances et entretiens dans les 30 prochains jours (ou en retard), et entretiens à moins de 500 km. */
    private fun month(context: AssistantContext): String {
        val today = context.now.toLocalDate()
        val deadlines = FollowUpPlanner.deadlines(context.followUp, today)
            .filter { (it.remainingDays ?: Long.MAX_VALUE) <= MONTH_DAYS }
            .map {
                "${it.deadline.spoken} ${phrases.leDate.replace(
                    "{date}",
                    greetings.dateWords(checkNotNull(it.deadline.dueDate)),
                )}"
            }
        val tasks = FollowUpPlanner.tasks(context.followUp, today).filter {
            (it.remainingDays ?: Long.MAX_VALUE) <= MONTH_DAYS ||
                (it.remainingKm ?: Int.MAX_VALUE) <= FollowUpPlanner.SOON_KM
        }.map { status ->
            val km = status.remainingKm
            if (km != null && (status.remainingDays == null || status.drivenByKm)) {
                "${status.task.spoken} dans ${thousands(km.coerceAtLeast(0))} kilomètres"
            } else {
                "${status.task.spoken} ${phrases.leDate.replace(
                    "{date}",
                    greetings.dateWords(checkNotNull(status.task.dueDate)),
                )}"
            }
        }
        val all = deadlines + tasks
        return if (all.isEmpty()) phrases.moisRien else phrases.moisListe.replace("{liste}", all.joinToString(" ; "))
    }

    private companion object {
        const val PERCENT = 100.0
        const val HUNDRED_KM = 100.0
        const val MONTH_DAYS = 30L
        val HOUR: DateTimeFormatter = DateTimeFormatter.ofPattern("H'h'mm")
    }
}

/** « 1 jour », « 21 jours » (sans signe). */
internal fun FeaturePhrases.dayCount(days: Long): String {
    val n = days.absoluteValue
    return if (n == 1L) jour else jours.replace("{n}", n.toString())
}

/** « 1 240 » : milliers séparés par une espace, comme à l'écrit. */
internal fun thousands(value: Int): String = String.format(java.util.Locale.FRENCH, "%,d", value).replace(' ', ' ')
    .replace(' ', ' ')

/** « 850 mètres », « 1,2 kilomètre », « 18 kilomètres ». */
internal fun kilometers(km: Double): String = when {
    km < 1 -> "${(km * METERS_PER_KM).roundToInt()} mètres"
    km < 2 -> "${FuelSpeech.decimal(km)} kilomètre"
    km < TEN_KM -> "${FuelSpeech.decimal(km)} kilomètres"
    else -> "${km.roundToInt()} kilomètres"
}

private const val METERS_PER_KM = 1_000
private const val TEN_KM = 10

private fun capitalized(text: String) = text.replaceFirstChar { it.uppercaseChar() }

/** Phrases des fonctions à la voix, lues depuis `assistant/fonctions_fr.json`. */
@Serializable
data class FeaturePhrases(
    val echeanceDans: String,
    val echeanceAujourdhui: String,
    val echeanceExpiree: String,
    val echeanceInconnue: String,
    val echeancesAucune: String,
    val entretienKm: String,
    val entretienKmRetard: String,
    val entretienDate: String,
    val entretienDateRetard: String,
    val entretienInconnu: String,
    val entretienAbsent: String,
    val jour: String,
    val jours: String,
    val ouvre: String,
    val associerArret: String,
    val ecrans: Map<String, String>,
    val reglages: Map<String, String>,
    val autonomie: String,
    val autonomieSansKm: String,
    val autonomieInconnue: String,
    val dernierTrajet: String,
    val aucunTrajet: String,
    val aujourdhuiBilan: String,
    val aujourdhuiAucun: String,
    val aujourdhuiMot: String,
    val hierMot: String,
    val leDate: String,
    val moisListe: String,
    val moisRien: String,
    val aideIci: Map<String, String>,
    val aideGenerale: String,
    val echeanceNotee: String,
    val echeanceDateIncomprise: String,
    val pleinNote: String,
    val pleinMontant: String,
    val pleinLitresIncompris: String,
    val pleinSansCompteur: String,
    val trajetPro: String,
    val trajetPerso: String,
    val envois: Map<String, String>,
) {
    companion object {
        private const val FRENCH_RESOURCE = "/assistant/fonctions_fr.json"

        fun loadFrench(): FeaturePhrases {
            val stream = checkNotNull(FeaturePhrases::class.java.getResourceAsStream(FRENCH_RESOURCE)) {
                "Ressource introuvable : $FRENCH_RESOURCE"
            }
            return Json.decodeFromString(serializer(), stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
        }
    }
}
