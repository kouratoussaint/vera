package com.fasosoft.vera.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.KeyEvent
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Ce qui joue : source (nom de l'appli), titre, artiste, pochette et avancement. Rien n'est gardé. */
data class MediaNow(
    val packageName: String,
    val source: String,
    val title: String?,
    val subtitle: String?,
    val art: Bitmap?,
    val playing: Boolean,
    val position: Long,
    val positionAt: Long,
    val speed: Float,
    val duration: Long,
) {
    /** Avancement de 0 à 1 à l'instant [now] (horloge depuis le démarrage), ou null sans durée connue. */
    fun progress(now: Long = SystemClock.elapsedRealtime()): Float? {
        if (duration <= 0) return null
        val current = if (playing) position + ((now - positionAt) * speed).toLong() else position
        return (current.toFloat() / duration).coerceIn(0f, 1f)
    }
}

/**
 * Bloc média du lanceur : lit les sessions média d'Android. Android ne les montre qu'aux applis
 * qui ont l'« accès aux notifications » (accordé par le conducteur). Pour un lecteur sans session
 * (v0.21), seuls le titre et l'artiste de la notification des lecteurs sont lus ([LegacyPlayer]).
 * Rien n'est enregistré.
 */
object MediaState {
    private val state = MutableStateFlow<MediaNow?>(null)
    val now: StateFlow<MediaNow?> = state

    private var manager: MediaSessionManager? = null
    private var controller: MediaController? = null
    private val handler = Handler(Looper.getMainLooper())
    private val sessions = MediaSessionManager.OnActiveSessionsChangedListener { list -> choose(list.orEmpty()) }
    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()

        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()

        override fun onSessionDestroyed() = choose(manager?.getActiveSessions(listener)?.toList().orEmpty())
    }
    private var appContext: Context? = null
    private lateinit var listener: ComponentName

    fun hasAccess(context: Context): Boolean =
        context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

    /** Réglage d'Android où le conducteur accorde l'accès. */
    fun accessSettings(): Intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    /** Appelé quand Android relie le service d'écoute : on suit les sessions média. */
    fun attach(context: Context) {
        val app = context.applicationContext
        appContext = app
        listener = ComponentName(app, MediaListener::class.java)
        LegacyPlayer.attach(app) { publish() }
        val msm = app.getSystemService(MediaSessionManager::class.java) ?: return
        manager = msm
        try {
            msm.addOnActiveSessionsChangedListener(sessions, listener, handler)
            choose(msm.getActiveSessions(listener))
        } catch (_: SecurityException) {
            // Accès retiré entre-temps : le bloc média invite à l'accorder de nouveau
        }
    }

    fun detach() {
        try {
            manager?.removeOnActiveSessionsChangedListener(sessions)
        } catch (_: SecurityException) {
            // Déjà détaché par Android
        }
        controller?.unregisterCallback(callback)
        controller = null
        manager = null
        LegacyPlayer.detach()
        state.value = null
    }

    fun playPause() {
        MusicKeeper.veraControlled()
        val c = controller.inCharge() ?: return LegacyPlayer.key(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        if (c.playbackState?.state ==
            PlaybackState.STATE_PLAYING
        ) {
            c.transportControls.pause()
        } else {
            c.transportControls.play()
        }
    }

    fun previous() {
        MusicKeeper.veraControlled()
        controller.inCharge()?.transportControls?.skipToPrevious() ?: LegacyPlayer.key(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    fun next() {
        MusicKeeper.veraControlled()
        controller.inCharge()?.transportControls?.skipToNext() ?: LegacyPlayer.key(KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    /** Commandes de la session suivie, pour relancer une musique arrêtée sans le vouloir ([MusicKeeper]). */
    internal val transport: MediaController.TransportControls? get() = controller.inCharge()?.transportControls

    /** La session qui joue, sinon la première ; celle de Vera (voix) est ignorée. */
    private fun choose(list: List<MediaController>) {
        val own = appContext?.packageName
        val candidates = list.filter { it.packageName != own }
        val chosen = candidates.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: candidates.firstOrNull()
        if (chosen?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(callback)
            controller = chosen
            chosen?.registerCallback(callback, handler)
        }
        publish()
    }

    private fun publish() {
        // v0.22 : une session en pause (Bluetooth) ne cache plus le lecteur de l'autoradio qui joue
        val c = controller.inCharge()
        val context = appContext
        if (c == null || context == null) {
            // Lecteur sans session média : sa notification et le son d'Android en tiennent lieu
            val legacy = context?.let(LegacyPlayer::now)
            state.value = legacy
            MusicKeeper.onPlayback(legacy?.packageName, legacy?.playing == true)
            return
        }
        val metadata = c.metadata
        val playback = c.playbackState
        MusicKeeper.onPlayback(c.packageName, playback?.state == PlaybackState.STATE_PLAYING)
        state.value = MediaNow(
            packageName = c.packageName,
            source = label(context, c.packageName),
            title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE),
            subtitle = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE),
            art = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART),
            playing = playback?.state == PlaybackState.STATE_PLAYING,
            position = playback?.position ?: 0,
            positionAt = playback?.lastPositionUpdateTime ?: SystemClock.elapsedRealtime(),
            speed = playback?.playbackSpeed ?: 1f,
            duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0,
        )
    }

    private fun label(context: Context, packageName: String): String = try {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        packageName
    }
}

/** Service d'écoute exigé par Android pour lire les sessions média ; les notifications sont ignorées. */
class MediaListener : NotificationListenerService() {
    override fun onListenerConnected() {
        MediaState.attach(this)
        // Notifications déjà là au moment de la liaison (lecteur lancé avant Vera)
        runCatching { activeNotifications }.getOrNull().orEmpty().forEach(LegacyPlayer::posted)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = LegacyPlayer.posted(sbn)

    override fun onNotificationRemoved(sbn: StatusBarNotification) = LegacyPlayer.removed(sbn)

    override fun onListenerDisconnected() {
        MediaState.detach()
    }
}

/**
 * Session à afficher et à piloter, ou null quand le lecteur sans session média passe devant :
 * il joue (ou jouait il y a peu) et la session, elle, ne joue pas (v0.22).
 */
private fun MediaController?.inCharge(): MediaController? =
    this?.takeUnless { LegacyPlayer.preferred(it.playbackState?.state == PlaybackState.STATE_PLAYING) }
