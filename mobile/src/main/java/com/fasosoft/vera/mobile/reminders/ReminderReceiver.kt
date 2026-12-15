package com.fasosoft.vera.mobile.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.fasosoft.vera.mobile.widget.Widgets

/** Réveil quotidien des rappels, et redémarrage du téléphone (le réveil est alors reprogrammé). */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) Reminders.schedule(context)
        Reminders.run(context)
        // 0.20 : les widgets aussi, chaque matin (« dans 23 jours » change)
        Widgets.refresh(context)
    }
}
