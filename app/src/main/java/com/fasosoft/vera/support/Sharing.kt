package com.fasosoft.vera.support

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.fasosoft.vera.BuildConfig
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.BackupFiles
import com.fasosoft.vera.core.support.CanLog
import com.fasosoft.vera.core.support.DiagnosticReport
import com.fasosoft.vera.core.support.Trials
import com.fasosoft.vera.device.CarCan
import com.fasosoft.vera.feature.assistant.pro.GarageReportBuilder
import com.fasosoft.vera.feature.assistant.pro.reportFromText
import com.fasosoft.vera.feature.followup.TripEntry
import com.fasosoft.vera.feature.followup.TripPeriod
import com.fasosoft.vera.feature.followup.TripsText
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.vehicle.Garages
import com.fasosoft.vera.vehicle.ReportPdf
import com.fasosoft.vera.vehicle.reportInput
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Ce que Vera peut envoyer (v0.30). */
enum class ShareKind(val formats: List<ShareFormat>) {
    REPORT(listOf(ShareFormat.PDF)),

    /** v0.48 : carnet en PDF (lisible partout) ou en tableur. */
    TRIPS(listOf(ShareFormat.PDF, ShareFormat.CSV)),

    /** Sauvegarde chiffrée : ni PDF ni texte, elle ne se relit qu'avec Vera et le mot de passe. */
    BACKUP(listOf(ShareFormat.BACKUP)),

    /** v0.40 : rapport d'essai (journal, stabilité, essais cochés) ; v0.48 : en PDF ou en texte. */
    TRIAL(listOf(ShareFormat.PDF, ShareFormat.TEXT)),

    /** v0.48 : relevé du boîtier CAN, en PDF ou en texte. */
    CAN(listOf(ShareFormat.PDF, ShareFormat.TEXT)),

    /**
     * v0.82.1 : journal de diagnostic, en fichier texte. Envoyé en texte brut, il arrivait sur le
     * téléphone en page web, les nombres transformés en numéros de téléphone.
     */
    DIAGNOSTIC(listOf(ShareFormat.TEXT)),
}

/** Format d'un fichier envoyé (v0.48) ; le premier format d'un envoi est celui par défaut. */
enum class ShareFormat(val extension: String, val mime: String) {
    PDF("pdf", "application/pdf"),
    CSV("csv", "text/csv"),
    TEXT("txt", "text/plain"),
    BACKUP("vera", "application/octet-stream"),
}

/** Issue d'un envoi : par Bluetooth, sur la clé faute de Bluetooth, ou rien. */
enum class ShareOutcome { BLUETOOTH, KEY, NOTHING, NO_PASSWORD }

/**
 * Envoi par Bluetooth (v0.30) : le fichier est préparé dans le cache de Vera, puis confié à
 * l'appli Bluetooth d'Android (choix du téléphone à l'écran). Beaucoup d'autoradios n'ont que
 * le Bluetooth mains libres : Vera enregistre alors le fichier sur la clé USB.
 */
object Sharing {
    /**
     * Prépare [kind], l'envoie par Bluetooth, sinon l'enregistre sur la clé ; v0.44 : carnet de
     * [period] ; v0.48 : au [format] choisi (PDF par défaut quand il existe).
     */
    suspend fun send(
        context: Context,
        kind: ShareKind,
        period: TripPeriod = TripPeriod.ALL,
        format: ShareFormat = kind.formats.first(),
    ): ShareOutcome {
        val file =
            withContext(Dispatchers.IO) { prepare(context, kind, period, format) } ?: return ShareOutcome.NO_PASSWORD
        return when {
            bluetooth(context, file, format.mime) -> ShareOutcome.BLUETOOTH
            withContext(Dispatchers.IO) { toKey(context, file) } != null -> ShareOutcome.KEY
            else -> ShareOutcome.NOTHING
        }
    }

    /** Confie [file] à l'appli Bluetooth d'Android ; faux si l'autoradio ne sait pas envoyer de fichiers. */
    fun bluetooth(context: Context, file: File, mime: String): Boolean {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.partage", file)
        val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        val targets = context.packageManager.queryIntentActivities(send, 0)
        DiagnosticLog.info(
            Area.APP,
            "Partage : ${targets.joinToString {
                it.activityInfo.packageName
            }.ifEmpty { "aucune appli" }}",
        )
        val target = targets.firstOrNull { it.activityInfo.packageName.contains(BLUETOOTH, ignoreCase = true) }
            ?.activityInfo ?: return false
        send.setClassName(target.packageName, target.name)
        context.grantUriPermission(target.packageName, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return runCatching { context.startActivity(send) }
            .onFailure { DiagnosticLog.warn(Area.APP, "Envoi Bluetooth impossible : ${it.message}") }
            .isSuccess
    }

    /** Copie [file] dans le dossier de Vera sur la première clé ou carte ; null sans clé. */
    fun toKey(context: Context, file: File): File? = Backups.removableDirs(context).firstOrNull()?.let { dir ->
        runCatching { file.copyTo(File(dir, file.name), overwrite = true) }.getOrNull()
    }

    private suspend fun prepare(context: Context, kind: ShareKind, period: TripPeriod, format: ShareFormat): File? {
        val dir = File(context.cacheDir, FOLDER).apply { mkdirs() }
        val name = Garages.garage.value.vehicle.name
        val vehicle = name.replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-')
        val today = LocalDate.now()
        return when (kind) {
            ShareKind.REPORT -> File(dir, "rapport-$vehicle-$today.pdf").also { file ->
                val report = GarageReportBuilder.french().build(reportInput())
                file.outputStream().use { ReportPdf(report).write(it) }
            }
            ShareKind.TRIPS -> tripsFile(
                File(dir, "carnet-$vehicle-${period.month(today) ?: today}.${format.extension}"),
                name,
                period,
                today,
            )
            ShareKind.TRIAL -> document(
                File(dir, "essai-vera-$today.${format.extension}"),
                trialReport(context),
                "Rapport d'essai",
            )
            ShareKind.DIAGNOSTIC -> File(dir, "vera-diagnostic-$today.${format.extension}").also {
                it.writeText(diagnosticReport(context))
            }
            ShareKind.CAN -> document(
                File(dir, "can-vera-$today.${format.extension}"),
                canReport(),
                "Relevé du boîtier CAN",
            )
            ShareKind.BACKUP -> File(dir, BackupFiles.name(today)).takeIf { file ->
                file.outputStream().use { Backups.toStream(context, it, "Bluetooth") } == BackupResult.DONE
            }
        }
    }

    /** Carnet de [period], en tableur ou en PDF selon l'extension de [file]. */
    private fun tripsFile(file: File, vehicle: String, period: TripPeriod, today: LocalDate): File {
        val trips = period.keep(VeraState.followUp.trips.value, today)
        return if (file.extension == ShareFormat.CSV.extension) {
            file.also { it.writeText(tripsCsv(trips)) }
        } else {
            document(file, TripsText.markdown(trips, vehicle, periodLabel(period, today)), "Carnet de trajets")
        }
    }

    /** v0.48 : un texte en PDF (mis en page comme le rapport garagiste) ou tel quel, selon [file]. */
    private fun document(file: File, text: String, title: String): File = file.also {
        if (file.extension == ShareFormat.PDF.extension) {
            val footer = "Vera ${BuildConfig.VERSION_NAME} · FasoSoft · ${LocalDate.now()}"
            file.outputStream().use { ReportPdf(reportFromText(text, title, footer)).write(it) }
        } else {
            file.writeText(text)
        }
    }

    private fun periodLabel(period: TripPeriod, today: LocalDate): String =
        period.month(today)?.format(MONTH)?.replaceFirstChar(Char::titlecase) ?: "Tout le carnet"

    private const val FOLDER = "partage"
    private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRENCH)
    private const val BLUETOOTH = "bluetooth"
}

/**
 * Rapport d'essai (v0.40) : le journal de diagnostic (appareil, stabilité, dernières lignes, sans
 * nom ni numéro) suivi des 30 essais et de leur résultat.
 */
internal fun trialReport(context: Context): String =
    diagnosticReport(context) + "\n" + Trials.report(TrialStore.results(context))

/** Journal de diagnostic nettoyé (appareil, stabilité, phrases non comprises, plantages, dernières lignes). */
internal fun diagnosticReport(context: Context): String = DiagnosticReport.build(
    DiagnosticInfo.collect(context),
    DiagnosticLog.entries.value,
    DiagnosticInfo.secrets(context),
    UnderstandingRecord.missedForReport(context),
)

/** v0.48 : relevé du boîtier CAN (dernières valeurs et changements récents), pour le PDF ou le texte. */
internal fun canReport(): String {
    val time = DateTimeFormatter.ofPattern("HH:mm:ss")
    val zone = ZoneId.systemDefault()
    val lines = CarCan.changes.value.asReversed().map { change ->
        CanLog.line(change, time.format(Instant.ofEpochMilli(change.atMillis).atZone(zone)))
    }
    return CanLog.markdown(
        CarCan.canbusId(),
        CarCan.values.value,
        lines,
        "Vera ${BuildConfig.VERSION_NAME} · ${LocalDate.now()}",
        CarCan.counters(),
    )
}

/** Carnet en CSV (séparateur « ; » pour un tableur français), du plus ancien au plus récent. */
internal fun tripsCsv(trips: List<TripEntry>): String = buildString {
    appendLine("date;depart;arrivee;duree_min;km;litres;montant_f;note")
    trips.sortedWith(compareBy<TripEntry> { it.date }.thenBy { it.start }).forEach { trip ->
        val km = String.format(java.util.Locale.FRENCH, "%.1f", trip.km)
        val liters = trip.liters?.let { String.format(java.util.Locale.FRENCH, "%.1f", it) }.orEmpty()
        appendLine(
            listOf(
                trip.date,
                trip.start,
                trip.end,
                trip.minutes,
                km,
                liters,
                trip.amount ?: "",
                trip.score ?: "",
            )
                .joinToString(";"),
        )
    }
}
