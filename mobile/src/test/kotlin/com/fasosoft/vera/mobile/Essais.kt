package com.fasosoft.vera.mobile

import android.content.Context

/** Aides des essais Robolectric (le coffre d'Android n'y existe pas). */
internal object Essais {
    /** Une Vera associée, au secret illisible : l'appli s'ouvre sur l'accueil. */
    fun associer(context: Context) {
        context.getSharedPreferences("vera_mobile_association", Context.MODE_PRIVATE).edit()
            .putString("id", "essai").commit()
    }
}
