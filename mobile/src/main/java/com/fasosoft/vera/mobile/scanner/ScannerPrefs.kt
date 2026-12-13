package com.fasosoft.vera.mobile.scanner

import android.content.Context
import androidx.core.content.edit
import com.fasosoft.vera.feature.obd.WifiAddress

/** Le boîtier choisi : en Wi-Fi (adresse locale) ou en Bluetooth (un appareil associé au téléphone). */
internal data class ScannerTarget(val wifi: Boolean, val address: WifiAddress, val device: String?, val name: String?)

/**
 * Réglages du boîtier OBD du téléphone (Vera Mobile 0.9), préférences `vera_mobile_boitier`.
 * Par défaut : Wi-Fi à 192.168.0.10:35000, l'adresse la plus répandue (celle du boîtier de Vera).
 */
internal class ScannerPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var target: ScannerTarget
        get() = ScannerTarget(
            wifi = prefs.getBoolean(WIFI, true),
            address = WifiAddress.parse(prefs.getString(HOST, null).orEmpty(), prefs.getInt(PORT, 0).toString())
                ?: WifiAddress.common.first(),
            device = prefs.getString(DEVICE, null),
            name = prefs.getString(NAME, null),
        )
        set(value) = prefs.edit {
            putBoolean(WIFI, value.wifi)
            putString(HOST, value.address.host)
            putInt(PORT, value.address.port)
            putString(DEVICE, value.device)
            putString(NAME, value.name)
        }

    /** Valeurs en plus à enregistrer, choisies dans « Toutes les valeurs » (codes des PID, 0.10). */
    var recorded: Set<Int>
        get() = codes(RECORDED)
        set(value) = prefs.edit { putStringSet(RECORDED, value.map { "%02X".format(it) }.toSet()) }

    /** Les PID que la dernière voiture lue fournit, pour montrer la liste hors liaison. */
    var supported: Set<Int>
        get() = codes(SUPPORTED)
        set(value) = prefs.edit { putStringSet(SUPPORTED, value.map { "%02X".format(it) }.toSet()) }

    private fun codes(key: String) = prefs.getStringSet(key, null).orEmpty().mapNotNull { it.toIntOrNull(HEX) }.toSet()

    private companion object {
        const val PREFS = "vera_mobile_boitier"
        const val WIFI = "wifi"
        const val HOST = "hote"
        const val PORT = "port"
        const val DEVICE = "appareil"
        const val NAME = "nom"
        const val RECORDED = "enregistrees"
        const val SUPPORTED = "fournies"
        const val HEX = 16
    }
}
