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

    private companion object {
        const val PREFS = "vera_mobile_boitier"
        const val WIFI = "wifi"
        const val HOST = "hote"
        const val PORT = "port"
        const val DEVICE = "appareil"
        const val NAME = "nom"
    }
}
