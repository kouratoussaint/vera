package com.fasosoft.vera.service

import android.content.Context
import com.fasosoft.vera.data.followup.setTripPurpose
import com.fasosoft.vera.feature.assistant.AssistantReply
import com.fasosoft.vera.feature.followup.FuelFill
import com.fasosoft.vera.feature.followup.TripEntry
import com.fasosoft.vera.feature.followup.TripPurpose
import com.fasosoft.vera.ui.VoiceScreens
import java.time.LocalDate

/**
 * Actions de la voix exécutées sans autre retour que la phrase de l'assistant : écrans et
 * réglages de Vera (v0.27), échéances et pleins dictés (v0.28).
 */
internal fun applyVoiceAction(context: Context, action: AssistantReply.Action) {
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
        else -> Unit
    }
}
