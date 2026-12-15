package com.fasosoft.vera.mobile.screens

import android.view.LayoutInflater
import android.widget.LinearLayout
import com.fasosoft.vera.core.sync.SettingKeys
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.car.CarModels
import com.fasosoft.vera.mobile.changes.ChangeQueue
import com.fasosoft.vera.mobile.changes.Pending
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.data.VeraValues

/**
 * Réglages de Vera depuis le téléphone (maquette MobileReglages, lot M2) : thème, seuils de vitesse,
 * annonces, prénom et véhicule. Une valeur en attente s'affiche en ambre jusqu'à ce que Vera
 * l'applique (à l'arrêt). Liste blanche du protocole 4 seulement.
 */
internal object VeraCard {
    fun fill(card: LinearLayout, inflater: LayoutInflater, actions: ScreenActions) {
        val context = card.context
        val copy = CopyStore.copy(context)
        val settings = SyncRead.settings(copy)
        if (settings == null) {
            Rows.note(card, R.string.vera_settings_waiting)
            return
        }
        val values = VeraValues(settings, Pending.settings(ChangeQueue.open(context)))
        val theme = values.theme()
        SettingRows.value(
            inflater,
            card,
            Setting(R.drawable.ic_vm_theme, R.string.vera_theme),
            shown(VeraValues.themeName(theme.value), theme.pending),
        ) {
            VeraSheets.theme(context, values, actions)
        }
        val limits = settings.speed.profiles.map(values::limit)
        val names = settings.speed.profiles.joinToString(" · ") { it.name }
        SettingRows.value(
            inflater,
            card,
            Setting(R.drawable.ic_vm_speed, R.string.vera_speed),
            shown(limits.joinToString(" · ") { it.value.toString() }, limits.any { it.pending }),
        ) { VeraSheets.speed(context, settings.speed, values, actions) }.also { it.settingTitle.text = names }
        val announces = VeraValues.ANNOUNCEMENTS.map { values.announce(it.first) }
        SettingRows.value(
            inflater,
            card,
            Setting(R.drawable.ic_vm_speech, R.string.vera_announces),
            shown(
                context.getString(
                    R.string.vera_announces_count,
                    announces.count {
                        it.value
                    },
                    announces.size,
                ),
                announces.any { it.pending },
            ),
        ) { VeraSheets.announces(context, values, actions) }
        val vehicle = SyncRead.vehicle(copy)
        val driver = values.text(SettingKeys.DRIVER_NAME, vehicle?.driver.orEmpty())
        val car = values.text(SettingKeys.VEHICLE_NAME, vehicle?.name.orEmpty())
        SettingRows.value(
            inflater,
            card,
            Setting(R.drawable.ic_vm_person, R.string.vera_names),
            shown(names(driver.value, car.value), driver.pending || car.pending),
        ) { VeraSheets.names(context, driver.value, car.value, actions) }
    }

    private fun shown(text: String, pending: Boolean) = Shown(text, pending)

    /** « Awa · Corolla » : le prénom et le modèle reconnu (sinon le début du nom du véhicule), 0.14. */
    fun names(driver: String, car: String): String {
        val model = CarModels.guess(car)?.shown ?: car.substringBefore(" ·").take(CAR_CHARS)
        return listOf(driver, model).filter { it.isNotBlank() }.joinToString(" · ")
    }

    private const val CAR_CHARS = 16
}
