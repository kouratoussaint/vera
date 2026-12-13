package com.fasosoft.vera.phone

import android.content.Context
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.BluetoothNudge
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.support.DiagnosticLog
import java.time.LocalDate

/**
 * v0.73 : un téléphone est associé mais le Bluetooth de l'autoradio est coupé. L'écoute de Vera
 * Mobile ([PhoneServer]) le constate toutes les 15 s ; après une minute, Vera propose de l'allumer
 * (« Vera, allume le Bluetooth »), une fois par jour au plus. Réglage dans Annonces de Vera.
 */
internal object BluetoothReminder {
    @Volatile private var offSince: Long? = null

    /** Appelé par l'écoute à chaque constat ; [off] : le Bluetooth est coupé. */
    fun observe(context: Context, off: Boolean) {
        if (!off) {
            offSince = null
            return
        }
        val now = System.currentTimeMillis()
        val since = offSince ?: now.also { offSince = it }
        val preferences = VeraPreferences(context)
        val today = LocalDate.now()
        val phones = PairedPhones.list(context).count { !it.pending }
        val reminded = preferences.bluetoothReminded
        if (!preferences.bluetoothReminder || !BluetoothNudge.due(phones, since, now, reminded, today)) return
        preferences.bluetoothReminded = today
        DiagnosticLog.info(Area.TELEPHONE, "Téléphone : Bluetooth coupé, allumage proposé")
        VeraService.say(context, BluetoothNudge.SENTENCE)
    }
}
