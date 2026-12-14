package com.fasosoft.vera.mobile.ui

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import java.util.concurrent.atomic.AtomicInteger

/**
 * Dev Vera Mobile, Vera Mobile 0.12 : ouvre une fenêtre d'Android qui rend un résultat (enregistrer
 * un fichier, choisir une photo) depuis une fenêtre de l'appli, sans passer par chaque activité.
 * Le résultat revient une fois, sur le fil principal ; false si l'écran n'est pas une activité.
 */
internal object Results {
    private val next = AtomicInteger()

    fun <I, O> launch(context: Context, contract: ActivityResultContract<I, O>, input: I, done: (O) -> Unit): Boolean {
        val activity = activity(context) ?: return false
        var launcher: ActivityResultLauncher<I>? = null
        launcher = activity.activityResultRegistry.register("vera-${next.incrementAndGet()}", contract) { result ->
            launcher?.unregister()
            done(result)
        }
        launcher.launch(input)
        return true
    }

    private fun activity(context: Context): ComponentActivity? {
        var current: Context? = context
        while (current is ContextWrapper && current !is ComponentActivity) current = current.baseContext
        return current as? ComponentActivity
    }
}
