package com.fasosoft.vera.feature.assistant

import com.fasosoft.vera.core.nlu.Command
import com.fasosoft.vera.core.nlu.FrenchNumbers
import com.fasosoft.vera.core.nlu.Intent
import com.fasosoft.vera.core.nlu.IntentMatcher
import com.fasosoft.vera.feature.assistant.pro.EcoSummary
import com.fasosoft.vera.feature.assistant.pro.HealthScore
import com.fasosoft.vera.feature.assistant.pro.ProSpeech
import com.fasosoft.vera.feature.assistant.trip.TalkSpeech
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.followup.FollowUpSpeech
import com.fasosoft.vera.feature.followup.FuelSpeech
import com.fasosoft.vera.feature.followup.Garage
import com.fasosoft.vera.feature.followup.TripEntry
import com.fasosoft.vera.feature.followup.TripLog
import com.fasosoft.vera.feature.followup.nextDriver
import com.fasosoft.vera.feature.followup.odometerSet
import com.fasosoft.vera.feature.greeting.GreetingBuilder
import com.fasosoft.vera.feature.greeting.GreetingPhrases
import com.fasosoft.vera.feature.obd.ObdSnapshot
import com.fasosoft.vera.feature.obd.ObdSpeech
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Ce que Vera sait au moment de répondre. */
data class AssistantContext(
    val now: LocalDateTime,
    val firstName: String,
    val speedKmh: Int?,
    val speedSettings: SpeedSettings,
    val lastSpoken: String?,
    val followUp: FollowUp = FollowUp(),
    val obd: ObdSnapshot = ObdSnapshot(),
    /** Véhicules et conducteurs (F19). */
    val garage: Garage = Garage.initial("", firstName),
    /** Éco-conduite du trajet en cours (F23), `null` hors trajet. */
    val eco: EcoSummary? = null,
    /** Carnet de trajets du véhicule actif (v0.19). */
    val trips: List<TripEntry> = emptyList(),
    /** Écran de Vera ouvert (« suivi », « carburant »…), pour l'aide de l'écran (v0.27). */
    val screen: String? = null,
    /** Capacité du réservoir de la fiche du véhicule, pour l'autonomie (v0.27). */
    val tankLiters: Int? = null,
    /** v0.52 : état de la clim lu sur le boîtier CAN, déjà en phrase ; `null` s'il n'arrive pas. */
    val air: String? = null,
)

/** Phrases du suivi de la voiture, du carburant, du moteur, des petites conversations et de la v1.2. */
data class CarSpeech(
    val followUp: FollowUpSpeech,
    val fuel: FuelSpeech,
    val engine: ObdSpeech,
    val talk: TalkSpeech,
    val pro: ProSpeech = ProSpeech.french(),
)

/**
 * Réponse de Vera : une phrase à dire (ou aucune) et une action éventuelle à exécuter.
 * [understood] est faux quand la phrase n'a été rattachée à aucune demande (signal « pas compris »).
 * v0.42 : [question] est la question que [text] pose ; la phrase suivante y répond ([Dialogue]).
 */
data class AssistantReply(
    val text: String?,
    val action: Action = Action.None,
    val understood: Boolean = true,
    val question: Question? = null,
) {
    sealed interface Action {
        data object None : Action

        /** v0.42 : « annule » : défaire la dernière action, si elle date de moins de 10 secondes. */
        data object Undo : Action

        /** Couper immédiatement la parole (« Vera, tais-toi ») ; la conversation continue. */
        data object Stop : Action

        /** Fin de la conversation (« c'est terminé ») : [text] prend congé, puis Vera arrête d'écouter. */
        data object EndConversation : Action

        /** Activer un profil de vitesse ; [text] confirme la nouvelle limite. */
        data class SetSpeedProfile(val profileId: String) : Action

        /** Nouveau relevé du compteur dicté par le conducteur (F17). */
        data class SetOdometer(val km: Int) : Action

        /**
         * Changer de thème (F14) : [themeId] « aurore », « carbone », « harmattan », « lagon », « neon »,
         * « cadran », « horizon », « course » ou « suivant ».
         */
        data class SetTheme(val themeId: String) : Action

        /** Noter un entretien fait le [date], au kilométrage estimé [km] s'il est connu. */
        data class RecordMaintenance(val taskId: String, val km: Int?, val date: LocalDate) : Action

        /** Passer au conducteur suivant (F19) ; [text] le salue. */
        data object NextDriver : Action

        /** Passer au véhicule suivant (F19) ; [text] le confirme. */
        data object NextVehicle : Action

        /** Ouvrir l'appli d'une sorte (v0.17) : [kind] « RADIO », « NAVIGATION », « MUSIC », « HOME »… */
        data class OpenApp(val kind: String) : Action

        /** Piloter la musique (v0.17) : [command] « next », « previous », « pause », « play » ou « what ». */
        data class Media(val command: String) : Action

        /** Ouvrir un écran de Vera (v0.27) : [screen] « suivi », « carburant », « trajets »… */
        data class OpenScreen(val screen: String) : Action

        /** Changer un réglage de Vera (v0.27) : [setting] « jour », « nuit », « lent », « sons-off »… */
        data class ChangeSetting(val setting: String) : Action

        /** Noter la date d'une échéance dictée (v0.28). */
        data class SetDeadline(val deadlineId: String, val date: LocalDate) : Action

        /** Noter un plein dicté (v0.28), au kilométrage estimé [km]. */
        data class AddFuel(val liters: Double, val amount: Int?, val km: Int) : Action

        /** Marquer le dernier trajet du carnet (v0.29) : [purpose] « PRO » ou « PERSO ». */
        data class SetTripPurpose(val purpose: String) : Action

        /** Envoyer par Bluetooth (v0.30) : [what] « rapport », « carnet » ou « sauvegarde ». */
        data class Share(val what: String) : Action

        /**
         * Régler l'autoradio (v0.33) : [command] comme l'argument de l'intention (« volume-plus »,
         * « radio-frequence »…), [value] le nombre dit (volume, fréquence en MHz). L'appli dit le résultat.
         */
        data class Device(val command: String, val value: Double? = null) : Action

        /**
         * Téléphone (v0.34) : [command] « appeler », « composer », « rappeler », « decrocher »,
         * « raccrocher », « refuser » ou « repertoire » ; [number] le numéro dicté, [name] le nom dit.
         */
        data class Phone(val command: String, val number: String? = null, val name: String? = null) : Action

        /**
         * Itinéraire (v0.34) : [query] la recherche confiée à l'appli de navigation, [spoken] le lieu
         * à dire ; [nearby] pour un service proche (« la station la plus proche »).
         */
        data class Navigate(val query: String, val spoken: String, val nearby: Boolean) : Action
    }
}

/**
 * Le « cerveau » de Vera pour les commandes vocales (F05) : comprend la phrase entendue et
 * prépare la réponse. Sans accès à Android, donc entièrement testable.
 */
class Assistant(
    private val matcher: IntentMatcher,
    private val phrases: AssistantPhrases,
    private val greetings: GreetingBuilder,
    private val speedPhrases: SpeedPhrases,
    private val car: CarSpeech,
) {
    private val followUp get() = car.followUp
    private val fuel get() = car.fuel
    private val engine get() = car.engine
    private val talk get() = car.talk

    /** Dernier sujet abordé, repris par « et maintenant ? » ou « encore » (v0.17). */
    private var lastTopic: Command? = null

    /** Phrases des applis et de la musique pilotées à la voix (v0.17). */
    val launcher = LauncherSpeech(phrases)

    /** Fonctions de l'appli à la voix (v0.27). */
    private val features = Features(FeaturePhrases.loadFrench(), greetings)

    /** Infos du jour et autres mesures du moteur (v0.35). */
    private val days = DayCommands.french(greetings)
    private val engineInfo = EngineInfo(days.phrases, car.engine)

    /** Phrases du dialogue (v0.42). */
    val dialogue: DialoguePhrases by lazy { DialoguePhrases.loadFrench() }

    fun respond(heard: String, context: AssistantContext): AssistantReply = respond(understand(heard), context)

    /** Ce que la phrase demande, sans y répondre (v0.42). */
    fun understand(heard: String): Command = matcher.match(heard)

    /** Réponse à une demande déjà comprise (v0.42 : réponse à une question de Vera). */
    fun respond(matched: Command, context: AssistantContext): AssistantReply {
        val command = if (matched.intent == Intent.FOLLOW) lastTopic ?: return say(phrases.suite) else matched
        if (command.intent in TOPICS) lastTopic = command
        return answer(command, context)
    }

    private fun answer(command: Command, context: AssistantContext): AssistantReply = when (command.intent) {
        Intent.TIME -> say(phrases.heure.replace("{heure}", greetings.timeWords(context.now)))
        Intent.DATE, Intent.DAY -> say(dateText(command, context, phrases, greetings, days))
        Intent.SPEED -> say(speedText(context, phrases))
        Intent.PROFILE -> profile(command.argument, context.speedSettings)
        Intent.FOLLOW_UP, Intent.ODOMETER, Intent.ODOMETER_SET, Intent.MAINTENANCE_DONE, Intent.FUEL ->
            followUpReply(command, context)
        Intent.OBD, Intent.SMALL_TALK, Intent.THEME, Intent.GREETING, Intent.THANKS -> companion(command, context)
        Intent.GARAGE, Intent.HEALTH, Intent.ECO -> pro(command, context)
        Intent.REPEAT, Intent.STOP, Intent.END, Intent.YES, Intent.NO, Intent.CHOICE, Intent.UNDO ->
            control(command, context, phrases, dialogue)
        Intent.HELP, Intent.DEADLINE, Intent.TASK, Intent.SCREEN, Intent.SETTING, Intent.REVIEW,
        Intent.DEADLINE_SET, Intent.FUEL_ADD, Intent.TRIP_PURPOSE, Intent.SHARE,
        ->
            // v0.61 : l'aide générale ouvre aussi la page « Que dire à Vera »
            features.reply(command, context)
                ?: AssistantReply(phrases.aide, AssistantReply.Action.OpenScreen("que-dire"))
        Intent.OPEN_APP, Intent.MEDIA, Intent.FOLLOW, Intent.DEVICE, Intent.PHONE, Intent.NAVIGATE ->
            launcherReply(command)
        Intent.TRIPS -> say(tripsText(command, context, phrases))
        Intent.UNKNOWN -> unknown(command, phrases, dialogue)
    }

    private fun profile(id: String?, settings: SpeedSettings): AssistantReply {
        val target = settings.profiles.firstOrNull { it.id == id } ?: return say(phrases.inconnu)
        return AssistantReply(speedPhrases.profileChanged(target), AssistantReply.Action.SetSpeedProfile(target.id))
    }

    /** F08, F09 : suivi de la voiture. */
    private fun followUpReply(command: Command, context: AssistantContext): AssistantReply = when (command.intent) {
        Intent.FOLLOW_UP -> say(followUp.summary(context.followUp, context.now.toLocalDate()))
        Intent.ODOMETER, Intent.ODOMETER_SET -> odometer(command, context)
        Intent.FUEL -> say(fuelText(command.argument, context, fuel))
        else -> maintenanceDone(command.argument, command.heard, context)
    }

    /**
     * F17 : « le compteur affiche cent quarante-huit mille » enregistre le kilométrage ; une
     * question sans nombre (« quel est le kilométrage ») donne le compteur estimé.
     */
    private fun odometer(command: Command, context: AssistantContext): AssistantReply {
        val km = FrenchNumbers.parse(command.heard)?.takeIf { it in 1..MAX_ODOMETER_KM }?.toInt()
        return when {
            km != null -> AssistantReply(followUp.odometerSet(km), AssistantReply.Action.SetOdometer(km))
            command.intent == Intent.ODOMETER_SET -> say(followUp.odometerSet(null))
            else -> say(followUp.odometer(context.followUp.odometer))
        }
    }

    /** F11 : moteur lu par le boîtier OBD ; F12 : salutations et petites conversations ; F14 : thème. */
    private fun companion(command: Command, context: AssistantContext): AssistantReply {
        val obd = context.obd
        val readings = obd.readings
        if (command.intent == Intent.THEME) {
            return AssistantReply(null, AssistantReply.Action.SetTheme(command.argument ?: "suivant"))
        }
        return say(
            when {
                command.intent == Intent.GREETING ->
                    phrases.salutation.replace("{titre}", greetings.title(context.firstName, context.now))
                command.intent == Intent.THANKS -> phrases.merci
                command.intent == Intent.SMALL_TALK ->
                    talk.smallTalk(command.argument, context.now.second) ?: phrases.inconnu
                command.argument in EngineInfo.TOPICS -> engineInfo.say(
                    command.argument.orEmpty(),
                    obd,
                    context.tankLiters,
                )
                command.argument == "clim" -> context.air ?: days.phrases.getValue("climInconnue")
                command.argument == "temperature" -> engine.temperature(readings?.coolantC, obd.connected)
                command.argument == "batterie" -> engine.battery(readings?.voltage, readings?.rpm, obd.connected)
                else -> engine.codes(obd.codes.takeIf { obd.connected }, obd.milOn)
            },
        )
    }

    /** F19 : conducteurs et véhicules ; F22 : santé ; F23 : éco-conduite. */
    private fun pro(command: Command, context: AssistantContext): AssistantReply {
        val garage = context.garage
        val pro = car.pro
        return when {
            command.intent == Intent.HEALTH ->
                say(pro.health(HealthScore.compute(context.followUp, context.obd, context.now.toLocalDate())))
            command.intent == Intent.ECO -> say(pro.ecoNow(context.eco))
            command.argument == "conducteur-suivant" && garage.drivers.size > 1 ->
                AssistantReply(pro.nextDriver(garage.nextDriver().driver.firstName), AssistantReply.Action.NextDriver)
            command.argument == "conducteur-suivant" -> say(pro.nextDriver(null))
            command.argument == "vehicule-suivant" && garage.vehicles.size > 1 ->
                AssistantReply(pro.nextVehicle(garage.nextVehicle().vehicle.name), AssistantReply.Action.NextVehicle)
            command.argument == "vehicule-suivant" -> say(pro.nextVehicle(null))
            command.argument == "quelle-voiture" -> say(pro.vehicle(garage.vehicle.name))
            else -> say(pro.driver(garage.driver.firstName))
        }
    }

    private fun maintenanceDone(taskId: String?, heard: String, context: AssistantContext): AssistantReply {
        val task = taskId?.let(context.followUp::task) ?: return say(phrases.inconnu)
        // v0.28 : « vidange faite à cent quarante-huit mille » ; sinon le compteur estimé
        val km = FrenchNumbers.parse(heard)?.takeIf { it in MIN_DICTATED_KM..MAX_ODOMETER_KM }?.toInt()
            ?: context.followUp.odometer.estimateKm
        val date = context.now.toLocalDate()
        return AssistantReply(followUp.done(task, km), AssistantReply.Action.RecordMaintenance(task.id, km, date))
    }

    companion object {
        /** Sujets repris par « et maintenant ? » : les demandes d'information, pas les actions. */
        private val TOPICS = setOf(
            Intent.TIME,
            Intent.DATE,
            Intent.SPEED,
            Intent.FOLLOW_UP,
            Intent.ODOMETER,
            Intent.FUEL,
            Intent.OBD,
            Intent.GARAGE,
            Intent.HEALTH,
            Intent.ECO,
            Intent.TRIPS,
            Intent.DEADLINE,
            Intent.TASK,
            Intent.REVIEW,
        )

        private const val MAX_ODOMETER_KM = 2_000_000L
        private const val MIN_DICTATED_KM = 1_000L

        /** Assemble l'assistant français avec toutes ses phrases. */
        fun french() = Assistant(
            IntentMatcher.loadFrench(),
            AssistantPhrases.loadFrench(),
            GreetingBuilder(GreetingPhrases.loadFrench()),
            SpeedPhrases.loadFrench(),
            CarSpeech(FollowUpSpeech.french(), FuelSpeech.french(), ObdSpeech.french(), TalkSpeech.french()),
        )
    }
}

/** Phrases des réponses, lues depuis `assistant/phrases_fr.json`. */
@Serializable
data class AssistantPhrases(
    val heure: String,
    val date: String,
    val vitesse: String,
    val vitesseInconnue: String,
    val aide: String,
    val rienARepeter: String,
    val salutation: String,
    val merci: String,
    val inconnu: String,
    val fin: String,
    val demain: String,
    val suite: String,
    val ouvre: String,
    val appIntrouvable: String,
    val musiqueAucune: String,
    val musiqueEnCours: String,
    val musiqueEnCoursTitre: String,
    val musiqueAcces: String,
    val trajetsSemaine: String,
    val trajetsMois: String,
    val trajetsBilan: String,
    val trajetsCarburant: String,
    val trajetsAucunSemaine: String,
    val trajetsAucunMois: String,
) {
    companion object {
        private const val FRENCH_RESOURCE = "/assistant/phrases_fr.json"

        fun loadFrench(): AssistantPhrases {
            val stream = checkNotNull(AssistantPhrases::class.java.getResourceAsStream(FRENCH_RESOURCE)) {
                "Ressource introuvable : $FRENCH_RESOURCE"
            }
            val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return Json.decodeFromString(serializer(), text)
        }
    }
}

private fun say(text: String) = AssistantReply(text)

/** v0.42 : entre deux demandes à égalité, Vera demande laquelle plutôt que « pas compris ». */
private fun unknown(command: Command, phrases: AssistantPhrases, dialogue: DialoguePhrases): AssistantReply {
    val (first, second) = command.alternatives.takeIf { it.size == 2 }
        ?: return AssistantReply(phrases.inconnu, understood = false)
    val text = dialogue.say("choix", "a" to first.phrase.orEmpty(), "b" to second.phrase.orEmpty())
    return AssistantReply(text, question = Question.Choose(command.alternatives))
}

private fun speedText(context: AssistantContext, phrases: AssistantPhrases): String {
    val speed = context.speedKmh ?: return phrases.vitesseInconnue
    return phrases.vitesse
        .replace("{vitesse}", speed.toString())
        .replace("{limite}", context.speedSettings.activeProfile.limitKmh.toString())
}

/** F10 : consommation, dernier plein, dépenses du mois. */
private fun fuelText(topic: String?, context: AssistantContext, fuel: FuelSpeech): String {
    val fills = context.followUp.fuel
    val today = context.now.toLocalDate()
    return when (topic) {
        "dernier" -> fuel.lastFill(fills, today)
        "depenses" -> fuel.monthSpending(fills, today)
        else -> fuel.consumption(fills, today)
    }
}

/** « Quel jour sommes-nous », ou « et demain ? » (argument « demain »). */
private fun dateText(
    command: Command,
    context: AssistantContext,
    phrases: AssistantPhrases,
    greetings: GreetingBuilder,
    days: DayCommands,
): String {
    // v0.35 : jours fériés, comptes à rebours, semaine, calculs
    if (command.intent == Intent.DAY) return days.reply(command, context.now.toLocalDate())
    val tomorrow = command.argument == "demain"
    val day = context.now.toLocalDate().let { if (tomorrow) it.plusDays(1) else it }
    return (if (tomorrow) phrases.demain else phrases.date).replace("{date}", greetings.dateWords(day))
}

/** « Mes trajets » : bilan de la semaine (ou du mois) du carnet. */
private fun tripsText(command: Command, context: AssistantContext, phrases: AssistantPhrases): String {
    val month = command.argument == "mois"
    val today = context.now.toLocalDate()
    val totals = if (month) TripLog.month(context.trips, today) else TripLog.week(context.trips, today)
    if (totals.count == 0) return if (month) phrases.trajetsAucunMois else phrases.trajetsAucunSemaine
    val count = if (totals.count == 1) "1 trajet" else "${totals.count} trajets"
    val fuel = totals.liters?.let { phrases.trajetsCarburant.replace("{litres}", FuelSpeech.decimal(it)) }.orEmpty()
    val bilan = phrases.trajetsBilan.replace("{n}", count)
        .replace("{km}", totals.km.roundToInt().toString())
        .replace("{duree}", hoursAndMinutes(totals.minutes)) + fuel
    return (if (month) phrases.trajetsMois else phrases.trajetsSemaine).replace("{bilan}", bilan)
}

/** « 3 heures 10 », « 1 heure », « 45 minutes ». */
internal fun hoursAndMinutes(minutes: Int): String {
    val hours = minutes / MINUTES_PER_HOUR
    val rest = minutes % MINUTES_PER_HOUR
    return when {
        hours == 0 -> "$rest minute" + if (rest > 1) "s" else ""
        rest == 0 -> "$hours heure" + if (hours > 1) "s" else ""
        else -> "$hours heure" + (if (hours > 1) "s " else " ") + rest
    }
}

private const val MINUTES_PER_HOUR = 60

/**
 * Répéter, se taire, finir la conversation, aide ; v0.42 : « annule », et « oui », « non »,
 * « le premier » quand Vera n'a rien demandé.
 */
private fun control(
    command: Command,
    context: AssistantContext,
    phrases: AssistantPhrases,
    dialogue: DialoguePhrases,
): AssistantReply = when (command.intent) {
    Intent.REPEAT -> say(context.lastSpoken ?: phrases.rienARepeter)
    Intent.STOP -> AssistantReply(null, AssistantReply.Action.Stop)
    Intent.END -> AssistantReply(phrases.fin, AssistantReply.Action.EndConversation)
    Intent.UNDO -> AssistantReply(null, AssistantReply.Action.Undo)
    Intent.YES, Intent.NO, Intent.CHOICE -> say(dialogue.say("rienDemande"))
    else -> say(phrases.aide)
}

/** Applis et musique : l'action est faite par l'appli, qui dit le résultat ([LauncherSpeech]). */
private fun launcherReply(command: Command): AssistantReply = when (command.intent) {
    // v0.33 : « mets la radio quatre-vingt-seize virgule quatre » règle la fréquence
    Intent.OPEN_APP -> DeviceCommands.tuning(command)
        ?: AssistantReply(null, AssistantReply.Action.OpenApp(command.argument ?: "ALL"))
    Intent.DEVICE -> DeviceCommands.reply(command)
    Intent.PHONE -> PhoneCommands.reply(command)
    Intent.NAVIGATE -> NavigationCommands.reply(command)
    Intent.MEDIA -> AssistantReply(null, AssistantReply.Action.Media(command.argument ?: "what"))
    else -> AssistantReply(null)
}
