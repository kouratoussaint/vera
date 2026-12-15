package com.fasosoft.vera.mobile.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.widget.TextView
import androidx.annotation.VisibleForTesting
import androidx.core.content.ContextCompat
import com.fasosoft.vera.core.support.DeviceCode
import com.fasosoft.vera.core.support.TokenResult
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.databinding.ViewNoteBinding
import com.fasosoft.vera.mobile.remote.Background
import com.fasosoft.vera.mobile.remote.DriveAccount
import com.fasosoft.vera.mobile.remote.DriveHistory
import com.fasosoft.vera.mobile.remote.DriveRemote
import com.fasosoft.vera.mobile.remote.RemoteRead
import com.fasosoft.vera.mobile.remote.RemoteResult
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Field
import com.fasosoft.vera.mobile.ui.Sheet

/**
 * Google Drive (lot M4) : relier le compte par un code (google.com/device), puis lire la dernière
 * sauvegarde de Vera loin de la voiture. Désactivé tant que le conducteur ne relie rien : c'est le
 * seul usage d'internet de Vera Mobile.
 */
internal object DriveSheet {
    private const val CODE_SP = 34f
    private const val TEXT_SP = 15f
    private const val MS = 1000L

    fun show(context: Context, actions: ScreenActions) {
        actions.play(Sound.SHEET)
        val sheet = Sheet(context, context.getString(R.string.drive_title))
        render(sheet, context, actions)
        sheet.show()
    }

    private fun render(sheet: Sheet, context: Context, actions: ScreenActions) {
        sheet.clear(context.getString(R.string.drive_title))
        when {
            !DriveRemote.configured() -> {
                text(sheet, R.string.drive_unconfigured)
                sheet.save.idle(R.drawable.ic_vm_done_bold, R.string.drive_close) { sheet.dismiss() }
            }
            !DriveAccount.linked(context) -> unlinked(sheet, context, actions)
            else -> DriveLinked.show(sheet, context, actions) { render(sheet, context, actions) }
        }
    }

    private fun unlinked(sheet: Sheet, context: Context, actions: ScreenActions) {
        text(sheet, R.string.drive_explain)
        note(sheet, R.string.drive_privacy)
        sheet.save.idle(R.drawable.ic_vm_backup, R.string.drive_link) {
            actions.play(Sound.TAP)
            sheet.save.busy(R.string.drive_asking)
            Background.run({ runCatching { DriveRemote.start() }.getOrNull() }) { code ->
                if (code == null) {
                    actions.play(Sound.ERROR)
                    actions.toast(context.getString(R.string.drive_offline))
                    render(sheet, context, actions)
                } else {
                    code(sheet, context, actions, code)
                }
            }
        }
    }

    /** Le code à taper sur google.com/device ; on attend la réponse de Google. */
    @VisibleForTesting
    internal fun code(sheet: Sheet, context: Context, actions: ScreenActions, code: DeviceCode) {
        sheet.clear(context.getString(R.string.drive_code_title))
        val big = TextView(context)
        big.text = code.userCode
        big.textSize = CODE_SP
        big.typeface = androidx.core.content.res.ResourcesCompat.getFont(context, R.font.sora_300)
        big.setTextColor(ContextCompat.getColor(context, R.color.vm_accent))
        big.setTextIsSelectable(true)
        sheet.content.addView(big)
        text(sheet, R.string.drive_code_explain)
        var waiting = true
        sheet.onDismiss { waiting = false }
        sheet.save.idle(R.drawable.ic_vm_backup, R.string.drive_open_page) {
            actions.play(Sound.TAP)
            context.getSystemService(ClipboardManager::class.java)
                ?.setPrimaryClip(ClipData.newPlainText("code", code.userCode))
            actions.toast(context.getString(R.string.drive_code_copied))
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(code.verificationUrl))) }
        }
        fun poll() {
            if (!waiting) return
            Background.run({
                runCatching { DriveRemote.poll(context, code) }.getOrDefault(TokenResult.Pending)
            }) { result ->
                when (result) {
                    is TokenResult.Granted -> {
                        actions.play(Sound.SUCCESS)
                        actions.toast(context.getString(R.string.drive_linked))
                        actions.refresh()
                        render(sheet, context, actions)
                    }
                    TokenResult.Pending, TokenResult.SlowDown -> Background.later(code.intervalSeconds * MS) { poll() }
                    else -> {
                        actions.play(Sound.ERROR)
                        actions.toast(context.getString(R.string.drive_refused))
                        render(sheet, context, actions)
                    }
                }
            }
        }
        Background.later(code.intervalSeconds * MS) { poll() }
    }

    fun text(sheet: Sheet, text: Int) {
        val view = TextView(sheet.content.context)
        view.setText(text)
        view.textSize = TEXT_SP
        view.setLineSpacing(0f, LINE)
        view.setTextColor(ContextCompat.getColor(view.context, R.color.vm_text_soft))
        sheet.content.addView(view)
    }

    fun note(sheet: Sheet, text: Int) {
        val note = ViewNoteBinding.inflate(LayoutInflater.from(sheet.content.context), sheet.content, true)
        note.noteText.setText(text)
        note.noteIcon.setImageResource(R.drawable.ic_vm_lock)
    }

    private const val LINE = 1.3f
}

/** Compte Google relié : dernière lecture, mot de passe, lire, délier. */
internal object DriveLinked {
    fun show(sheet: Sheet, context: Context, actions: ScreenActions, again: () -> Unit) {
        val last = DriveHistory.last(context)
        val info = TextView(context)
        info.textSize = INFO_SP
        info.setTextColor(ContextCompat.getColor(context, R.color.vm_text_soft))
        info.text = last?.let { (name, at) ->
            context.getString(R.string.drive_last, name, com.fasosoft.vera.mobile.data.Ages.moment(at))
        } ?: context.getString(R.string.drive_never)
        sheet.content.addView(info)
        val stored = DriveAccount.password(context) != null
        val password = if (stored) {
            null
        } else {
            Field.add(
                sheet.content,
                R.string.drive_password,
                "",
                Field.Companion.Kind.PASSWORD,
            )
        }
        var remember = false
        if (!stored) {
            SettingRows.toggle(
                LayoutInflater.from(context),
                sheet.content,
                Setting(R.drawable.ic_vm_lock, R.string.drive_remember),
                remember,
            ) {
                remember = it
            }
        }
        DriveSheet.note(sheet, R.string.drive_read_note)
        sheet.save.idle(R.drawable.ic_vm_sync, R.string.drive_read) {
            actions.play(Sound.TAP)
            sheet.save.busy(R.string.drive_reading)
            val typed = password?.text?.takeIf { it.isNotEmpty() }?.toCharArray()
            Background.run({ RemoteRead.run(context, typed, remember) }) { result ->
                done(context, actions, result)
                again()
            }
        }
        sheet.secondary(context.getString(R.string.drive_unlink)) {
            actions.play(Sound.TAP)
            Background.run({ DriveRemote.unlink(context) }) {
                actions.refresh()
                again()
            }
        }
    }

    private fun done(context: Context, actions: ScreenActions, result: RemoteResult) {
        val (sound, text) = when (result) {
            RemoteResult.UPDATED -> Sound.SYNC to R.string.drive_updated
            RemoteResult.ALREADY -> Sound.SUCCESS to R.string.drive_already
            RemoteResult.NO_COPY -> Sound.SUCCESS to R.string.drive_no_copy
            RemoteResult.NO_BACKUP -> Sound.ERROR to R.string.drive_no_backup
            RemoteResult.NEED_PASSWORD -> Sound.ERROR to R.string.drive_need_password
            RemoteResult.WRONG_PASSWORD -> Sound.ERROR to R.string.drive_wrong_password
            RemoteResult.OFFLINE -> Sound.ERROR to R.string.drive_offline
            RemoteResult.UPDATE_PHONE -> Sound.ERROR to R.string.drive_update_phone
        }
        actions.play(sound)
        actions.toast(context.getString(text))
        if (result == RemoteResult.UPDATED) actions.refresh()
    }

    private const val INFO_SP = 15f
}
