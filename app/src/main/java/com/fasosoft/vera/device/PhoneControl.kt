package com.fasosoft.vera.device

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.feature.assistant.AssistantReply
import com.fasosoft.vera.feature.assistant.DeviceSpeech
import com.fasosoft.vera.feature.assistant.PhoneCommands
import com.fasosoft.vera.support.DiagnosticLog

/**
 * Appels à la voix (v0.34) par le module Bluetooth du service FYT : appeler un contact ou un
 * numéro, rappeler, décrocher, raccrocher, refuser. Sans le service, le clavier du téléphone de
 * l'autoradio s'ouvre avec le numéro. Ni nom ni numéro au journal. Renvoie la phrase à dire, ou
 * null pour se taire (pendant un appel).
 */
object PhoneControl {
    private val speech get() = DeviceSpeech.french

    private val SIMPLE = mapOf(
        "rappeler" to intArrayOf(Syu.C_REDIAL),
        "decrocher" to intArrayOf(Syu.C_PICKUP),
        "raccrocher" to intArrayOf(Syu.C_HANG),
        "refuser" to intArrayOf(Syu.C_REJECT, Syu.C_HANG),
    )

    fun perform(context: Context, action: AssistantReply.Action.Phone): String? {
        val said = when (action.command) {
            PhoneCommands.CALL, PhoneCommands.DIAL -> call(context, action)
            "repertoire" -> if (PhoneBook.request()) speech.say("repertoire") else speech.say("injoignable")
            else -> simple(action.command)
        }
        DiagnosticLog.info(Area.APP, "Téléphone : commande ${action.command}")
        return said?.takeIf { it.isNotEmpty() }
    }

    private fun simple(command: String): String? {
        val codes = SIMPLE[command] ?: return speech.say("injoignable")
        val done = codes.map { Autoradio.current.cmd(Autoradio.BT, it) }.any { it }
        return when {
            PhoneBook.connected == false -> speech.say("pasDeTelephone")
            done -> speech.say(command)
            else -> speech.say("injoignable")
        }
    }

    private fun call(context: Context, action: AssistantReply.Action.Phone): String {
        val contact = action.name?.let(PhoneBook::find)
        val number = action.number ?: contact?.number
        return when {
            number == null && PhoneBook.isEmpty -> speech.say("repertoireVide")
            number == null -> speech.say("contactInconnu", "nom" to action.name.orEmpty())
            PhoneBook.connected == false -> speech.say("pasDeTelephone")
            Autoradio.current.cmd(Autoradio.BT, Syu.C_DIAL, strings = arrayOf(number)) ->
                contact?.let { speech.say("appel", "nom" to it.name) }
                    ?: speech.say("appelNumero", "numero" to PhoneCommands.spoken(number))
            else -> keypad(context, number)
        }
    }

    /** Repli : le clavier du téléphone avec le numéro, l'appel reste à lancer d'un appui. */
    private fun keypad(context: Context, number: String): String = try {
        context.startActivity(
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        speech.say("composeurOuvert")
    } catch (_: ActivityNotFoundException) {
        speech.say("injoignable")
    }
}
