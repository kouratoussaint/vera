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
    fun open(context: Context, action: AssistantReply.Action.Navigate, preferred: String?): String {
        val speech = DeviceSpeech.french
        val uri = Uri.parse("geo:0,0?q=${Uri.encode(action.query)}")
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val withApp = preferred?.let { Intent(intent).setPackage(it) }
        val opened = listOfNotNull(withApp, intent).any { start(context, it) }
        DiagnosticLog.info(Area.APP, "Navigation : ${if (opened) "recherche confiée à l'appli" else "aucune appli"}")
        return when {
            !opened -> speech.say("pasDeNavigation")
            action.nearby -> speech.say("recherche", "quoi" to action.spoken)
            else -> speech.say("itineraire", "lieu" to action.spoken)
        }
    }

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
