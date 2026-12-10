package com.fasosoft.vera.launcher

import android.content.Context
import android.content.Intent
import android.media.session.MediaController
import android.os.SystemClock
import android.view.KeyEvent
import androidx.annotation.StringRes
import com.fasosoft.vera.MainActivity
import com.fasosoft.vera.R
import com.fasosoft.vera.device.DeviceControl
import com.fasosoft.vera.device.NavigationControl
import com.fasosoft.vera.device.PhoneControl
import com.fasosoft.vera.feature.assistant.AssistantReply
import com.fasosoft.vera.feature.assistant.LauncherSpeech
import com.fasosoft.vera.feature.launcher.AppEntry
import com.fasosoft.vera.feature.launcher.AppVoice
import com.fasosoft.vera.feature.launcher.ShortcutKind
import com.fasosoft.vera.feature.launcher.ShortcutResolver
import com.fasosoft.vera.feature.launcher.ShortcutTarget

/**
 * Applis et musique à la voix (v0.17), depuis le service : « ouvre la radio », « ouvre ZLink »,
 * « morceau suivant », « qu'est-ce qui joue ». Renvoie à chaque fois la phrase à dire (ou null).
 */
class VoiceApps(context: Context, private val speech: LauncherSpeech) {
    private val appContext = context.applicationContext
    private val installed = InstalledApps(appContext)
    private var apps: List<AppEntry> = emptyList()
    private var loadedAt: Long? = null

    /** Applis de l'autoradio, relues au plus toutes les [CACHE_MS]. */
    @Synchronized
    fun apps(): List<AppEntry> {
        val now = SystemClock.elapsedRealtime()
        if (loadedAt?.let { now - it < CACHE_MS } != true) {
            apps = installed.load()
            loadedAt = now
        }
        return apps
    }

    /** Formulations « ouvre <nom> » pour la reconnaissance vocale. */
    fun grammar(): List<String> = AppVoice.grammar(
        apps().filter {
            it.packageName != appContext.packageName
        }.map { it.label },
    )

    /** Action d'une réponse : ouvrir une appli ou piloter la musique ; renvoie la phrase à dire. */
    fun perform(action: AssistantReply.Action): String? = when (action) {
        is AssistantReply.Action.OpenApp -> open(action.kind)
        is AssistantReply.Action.Media -> media(action.command)
        // v0.33 : réglages de l'autoradio
        is AssistantReply.Action.Device -> DeviceControl.perform(appContext, action)
        // v0.34 : téléphone et itinéraires
        is AssistantReply.Action.Phone -> PhoneControl.perform(appContext, action)
        is AssistantReply.Action.Navigate -> NavigationControl.open(
            appContext,
            action,
            ShortcutResolver.resolve(ShortcutKind.NAVIGATION, apps(), appContext.packageName)?.packageName,
        )
        else -> null
    }

    /** « Ouvre la radio » : le raccourci choisi dans le lanceur pour cette sorte, sinon l'appli trouvée. */
    fun open(kindName: String): String = openScreen(kindName) ?: openKind(kindName)

    /** L'accueil ou toutes les applis : des écrans de Vera. */
    private fun openScreen(kindName: String): String? {
        val screen = when (kindName) {
            HOME -> if (LauncherMode.enabled(appContext)) LauncherActivity::class.java else MainActivity::class.java
            ShortcutKind.ALL.name -> LauncherAppsActivity::class.java
            else -> null
        } ?: return null
        appContext.startActivity(Intent(appContext, screen).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return speech.opened(
            appContext.getString(
                if (kindName ==
                    HOME
                ) {
                    R.string.voice_kind_home
                } else {
                    R.string.voice_kind_all
                },
            ),
        )
    }

    private fun openKind(kindName: String): String {
        val kind = ShortcutKind.entries.firstOrNull { it.name == kindName } ?: ShortcutKind.MUSIC
        val name = appContext.getString(spoken(kind))
        val chosen = LauncherStore(appContext).config.slots.filterIsInstance<ShortcutTarget.App>()
            .mapNotNull { target -> apps().firstOrNull { it.key == target.key } }
            .firstOrNull { ShortcutResolver.kindOf(it) == kind }
        val app = chosen ?: ShortcutResolver.resolve(kind, apps(), appContext.packageName)
        return if (app != null && installed.open(appContext, app)) speech.opened(name) else speech.missing(name)
    }

    /** « Ouvre ZLink » : l'appli nommée, ou null si aucune ne correspond. */
    fun openNamed(heard: String): String? {
        val key = AppVoice.find(heard, apps().associate { it.key to it.label }) ?: return null
        val app = apps().firstOrNull { it.key == key }
        return app?.takeIf { installed.open(appContext, it) }?.let { speech.opened(it.label) }
    }

    /** Musique : suivant, précédent, pause, lecture, ou ce qui joue. */
    fun media(command: String): String? {
        val now = MediaState.now.value
        val controls = MediaState.transport
        return when {
            !MediaState.hasAccess(appContext) -> speech.needAccess()
            command == PLAY && now == null -> open(ShortcutKind.MUSIC.name)
            command == WHAT -> now?.let { speech.nowPlaying(it.title, it.subtitle, it.source) } ?: speech.noMusic()
            now == null -> speech.noMusic()
            else -> send(command, controls, now.playing)
        }
    }

    /**
     * Commande envoyée au lecteur ; rien à dire, la musique répond d'elle-même. Sans session
     * média ([controls] nul), elle part en touche média ([LegacyPlayer]).
     */
    private fun send(command: String, controls: MediaController.TransportControls?, playing: Boolean): String? {
        MusicKeeper.veraControlled()
        val key = when (command) {
            NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT.also { controls?.skipToNext() }
            PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS.also { controls?.skipToPrevious() }
            PAUSE -> KeyEvent.KEYCODE_MEDIA_PAUSE.takeIf { playing }?.also { controls?.pause() }
            else -> KeyEvent.KEYCODE_MEDIA_PLAY.takeIf { !playing }?.also { controls?.play() }
        }
        if (controls == null && key != null) LegacyPlayer.key(key)
        return null
    }

    @StringRes
    private fun spoken(kind: ShortcutKind): Int = when (kind) {
        ShortcutKind.MUSIC -> R.string.voice_kind_music
        ShortcutKind.RADIO -> R.string.voice_kind_radio
        ShortcutKind.NAVIGATION -> R.string.voice_kind_navigation
        ShortcutKind.PHONE -> R.string.voice_kind_phone
        ShortcutKind.VIDEO -> R.string.voice_kind_video
        ShortcutKind.MIRROR -> R.string.voice_kind_mirror
        ShortcutKind.SETTINGS -> R.string.voice_kind_settings
        else -> R.string.voice_kind_all
    }

    private companion object {
        const val CACHE_MS = 5 * 60_000L
        const val HOME = "HOME"
        const val NEXT = "next"
        const val PREVIOUS = "previous"
        const val PAUSE = "pause"
        const val PLAY = "play"
        const val WHAT = "what"
    }
}
