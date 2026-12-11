package com.fasosoft.vera.support

import android.app.AlertDialog
import android.view.View
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.matches
import com.fasosoft.vera.databinding.DialogPasswordBinding
import com.fasosoft.vera.ui.TypingGuard
import com.fasosoft.vera.ui.VeraActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * v0.45 : « Vérifier le mot de passe » de la sauvegarde. Le mot de passe tapé est comparé à la
 * clé gardée (jamais au mot de passe, que Vera ne garde pas) puis effacé de la mémoire.
 */
internal object PasswordCheckDialog {
    fun show(activity: VeraActivity, onDone: () -> Unit) {
        val view = DialogPasswordBinding.inflate(activity.layoutInflater)
        view.confirm.visibility = View.GONE
        val builder = AlertDialog.Builder(activity)
            .setTitle(R.string.backup_check_title)
            .setView(view.root)
            .setPositiveButton(R.string.backup_check_go) { _, _ ->
                check(activity, view.password.text.toString().toCharArray(), onDone)
            }
            .setNegativeButton(R.string.follow_up_cancel, null)
        TypingGuard.show(activity, builder)
    }

    private fun check(activity: VeraActivity, password: CharArray, onDone: () -> Unit) =
        activity.lifecycleScope.launch {
            val key = BackupKeys.load(activity) ?: return@launch
            val right = withContext(Dispatchers.Default) { key.matches(password) }
            password.fill(' ')
            if (right) PasswordChecks.mark(activity)
            DiagnosticLog.info(Area.APP, "Mot de passe de sauvegarde vérifié : ${if (right) "bon" else "différent"}")
            val message = if (right) R.string.backup_check_ok else R.string.backup_check_wrong
            Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
            onDone()
        }
}
