package com.fasosoft.vera.ui

import android.app.AlertDialog
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.feature.speed.Typing
import com.fasosoft.vera.service.VeraState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * v0.45 : aucune saisie au clavier au-dessus de 10 km/h ([Typing]), même sans mode conduite.
 * Une fenêtre de saisie ne s'ouvre pas en roulant, et se referme si la voiture démarre ; le
 * clavier des écrans eux-mêmes est bloqué en roulant ([attach]).
 */
internal object TypingGuard {
    fun moving(): Boolean = !Typing.allowed(VeraState.speed.value.speedKmh)

    /** Ouvre la fenêtre de saisie à l'arrêt ; en roulant, dit pourquoi elle ne s'ouvre pas. */
    fun show(activity: VeraActivity, builder: AlertDialog.Builder): AlertDialog? {
        if (moving()) {
            refuse(activity)
            return null
        }
        val dialog = builder.show()
        activity.lifecycleScope.launch {
            VeraState.speed.first { !Typing.allowed(it.speedKmh) || !dialog.isShowing }
            if (dialog.isShowing) {
                dialog.dismiss()
                refuse(activity)
            }
        }
        return dialog
    }

    /** Bloque le clavier de l'écran en roulant, le rend à l'arrêt. */
    fun attach(activity: VeraActivity) {
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                VeraState.speed.collect { live ->
                    val window = activity.window
                    if (Typing.allowed(live.speedKmh)) {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
                    } else {
                        activity.currentFocus?.let { view ->
                            activity.getSystemService(InputMethodManager::class.java)
                                ?.hideSoftInputFromWindow(view.windowToken, 0)
                            view.clearFocus()
                        }
                        window.addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
                    }
                }
            }
        }
    }

    private fun refuse(activity: VeraActivity) =
        Toast.makeText(activity, R.string.typing_stopped_only, Toast.LENGTH_LONG).show()
}
