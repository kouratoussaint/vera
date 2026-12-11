package com.fasosoft.vera.service

import android.content.Context
import com.fasosoft.vera.data.followup.setTripPurpose
import com.fasosoft.vera.feature.assistant.AssistantReply
import com.fasosoft.vera.feature.followup.FuelFill
import com.fasosoft.vera.feature.followup.TripEntry
import com.fasosoft.vera.feature.followup.TripPurpose
import com.fasosoft.vera.support.ShareKind
import com.fasosoft.vera.support.ShareOutcome
import com.fasosoft.vera.support.Sharing
import com.fasosoft.vera.support.shareMessage
import com.fasosoft.vera.ui.VoiceScreens
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Actions de la voix exécutées sans autre retour que la phrase de l'assistant : écrans et
 * réglages de Vera (v0.27), échéances et pleins dictés (v0.28).
 */
internal fun applyVoiceAction(
    context: Context,
    action: AssistantReply.Action,
    scope: CoroutineScope,
    say: (String) -> Unit,
) {
    when (action) {
        is AssistantReply.Action.OpenScreen, is AssistantReply.Action.ChangeSetting -> VoiceScreens.perform(
            context,
            action,
        )
        is AssistantReply.Action.SetDeadline -> VeraState.followUp.setDeadline(action.deadlineId, action.date)
        is AssistantReply.Action.AddFuel -> VeraState.followUp.addFuel(
            FuelFill(date = LocalDate.now(), km = action.km, liters = action.liters, amount = action.amount),
        )
        is AssistantReply.Action.SetTripPurpose ->
            VeraState.followUp.trips.value
                .maxWithOrNull(compareBy<TripEntry> { it.date }.thenBy { it.start })
                ?.let { VeraState.followUp.setTripPurpose(it.id, TripPurpose.valueOf(action.purpose)) }
        // v0.30 : par Bluetooth, sinon sur la clé ; Vera dit ce qui s'est passé si le Bluetooth manque
        is AssistantReply.Action.Share -> scope.launch {
            val kind = when (action.what) {
                "carnet" -> ShareKind.TRIPS
                "sauvegarde" -> ShareKind.BACKUP
                "essai" -> ShareKind.TRIAL
                else -> ShareKind.REPORT
            }
            val outcome = Sharing.send(context, kind)
            if (outcome != ShareOutcome.BLUETOOTH) say(context.getString(shareMessage(outcome)))
        }
        else -> Unit
    }
}
