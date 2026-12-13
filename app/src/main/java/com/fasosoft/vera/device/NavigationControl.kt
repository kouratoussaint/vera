package com.fasosoft.vera.device

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.feature.assistant.AssistantReply
import com.fasosoft.vera.feature.assistant.DeviceSpeech
import com.fasosoft.vera.support.DiagnosticLog

/**
 * Itinéraires à la voix (v0.34) : la recherche part vers l'appli de navigation (lien `geo:`), de
 * préférence celle du raccourci Navigation. Vera ne garde ni le lieu ni la position ; le journal ne
 * dit que si l'appli a été trouvée.
 */
object NavigationControl {
    /**
     * v0.76 (rapport d'essai du 13 déc. : « itinéraire vers une ville » en problème) : pour une ville
     * ou un lieu, le guidage part directement (`google.navigation:`, Google Maps) au lieu d'une simple
     * recherche sur la carte ; repli sur la recherche `geo:` si aucune appli ne le prend. Un service
     * proche reste une recherche (plusieurs réponses à choisir).
     */
    fun open(context: Context, action: AssistantReply.Action.Navigate, preferred: String?): String {
        val speech = DeviceSpeech.french
        val search = view("geo:0,0?q=${Uri.encode(action.query)}")
        val guidance = view("google.navigation:q=${Uri.encode(action.query)}").takeUnless { action.nearby }
        val searches = listOfNotNull(preferred?.let { Intent(search).setPackage(it) }, search)
        val way = when {
            guidance != null && start(context, guidance) -> "guidage lancé"
            searches.any { start(context, it) } -> "recherche confiée à l'appli"
            else -> null
        }
        val opened = way != null
        DiagnosticLog.info(Area.APP, "Navigation : ${way ?: "aucune appli"}")
        return when {
            !opened -> speech.say("pasDeNavigation")
            action.nearby -> speech.say("recherche", "quoi" to action.spoken)
            else -> speech.say("itineraire", "lieu" to action.spoken)
        }
    }

    private fun view(uri: String) = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
