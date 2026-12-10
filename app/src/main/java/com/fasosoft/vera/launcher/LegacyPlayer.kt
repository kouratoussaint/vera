package com.fasosoft.vera.launcher

import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import android.view.KeyEvent
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.feature.launcher.AppCategory
import com.fasosoft.vera.feature.launcher.ShortcutKind
import com.fasosoft.vera.feature.launcher.ShortcutResolver
import com.fasosoft.vera.support.DiagnosticLog

/**
 * Lecteurs sans session média (v0.21) : le lecteur audio de l'autoradio (com.syu.music) n'en
 * publie pas, et le bloc musique restait vide. Vera lit alors seulement la notification des
 * lecteurs de musique ou de radio (titre et artiste, rien d'autre, rien de gardé), sait si de la
 * musique joue par Android, et pilote le lecteur par les touches média (lecture, pause, pistes).
 */
object LegacyPlayer {
    private const val POLL_MS = 1_000L

    /** Le lecteur sans session reste celui du bloc musique pendant ce temps après s'être tu. */
    private const val RECENT_MS = 30 * 60_000L

    private val handler = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var players: Set<String> = emptySet()
    private var defaultPlayer: String? = null
    private var notified: Triple<String, String?, String?>? = null
    private var active = false
    private var lastActiveAt: Long? = null
    private var onChange: () -> Unit = {}
    private val poll = object : Runnable {
        override fun run() {
            val now = musicActive()
            if (now) lastActiveAt = SystemClock.elapsedRealtime()
            if (now != active) {
                active = now
                onChange()
            }
            handler.postDelayed(this, POLL_MS)
        }
    }

    /** Relié avec le service d'écoute des notifications ; [changed] redessine le bloc musique. */
    fun attach(context: Context, changed: () -> Unit) {
        val app = context.applicationContext
        appContext = app
        onChange = changed
        val apps = InstalledApps(app).load().filter { it.packageName != app.packageName }
        players = apps.filter {
            it.category == AppCategory.AUDIO ||
                ShortcutResolver.kindOf(it) in setOf(ShortcutKind.MUSIC, ShortcutKind.RADIO)
        }.map { it.packageName }.toSet()
        defaultPlayer = ShortcutResolver.resolve(ShortcutKind.MUSIC, apps, app.packageName)?.packageName
        DiagnosticLog.info(Area.APP, "Musique : lecteurs ${players.sorted().joinToString()}, par défaut $defaultPlayer")
        SyuMusic.attach(app, changed)
        handler.removeCallbacks(poll)
        handler.post(poll)
    }

    fun detach() {
        handler.removeCallbacks(poll)
        appContext?.let(SyuMusic::detach)
        notified = null
        active = false
    }

    /** Notification publiée : seules celles des lecteurs comptent, seuls titre et artiste sont lus. */
    fun posted(sbn: StatusBarNotification) {
        if (sbn.packageName !in players) return
        val extras = sbn.notification.extras
        if (notified?.first != sbn.packageName) {
            val titled = extras.getCharSequence(Notification.EXTRA_TITLE) != null
            DiagnosticLog.info(Area.APP, "Musique : notification de ${sbn.packageName}, titre lu : $titled")
        }
        notified = Triple(
            sbn.packageName,
            extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
        )
        onChange()
    }

    fun removed(sbn: StatusBarNotification) {
        if (notified?.first != sbn.packageName) return
        notified = null
        onChange()
    }

    /**
     * Vrai si le lecteur sans session doit passer devant une session qui ne joue pas
     * ([sessionPlaying] faux) : du son joue sans session, ou en jouait il y a moins de 30 min.
     */
    fun preferred(sessionPlaying: Boolean): Boolean {
        if (sessionPlaying) return false
        val recent = lastActiveAt?.let { SystemClock.elapsedRealtime() - it < RECENT_MS } == true
        return active ||
            SyuMusic.track?.playingAt(SystemClock.elapsedRealtime(), false) == true ||
            (recent && (notified != null || defaultPlayer != null))
    }

    /** Ce qui joue d'après la notification du lecteur et le son d'Android, ou null si rien. */
    fun now(context: Context): MediaNow? {
        // v0.32 : le morceau annoncé par le lecteur FYT passe avant la notification (sans titre)
        val heard = SyuMusic.track?.takeIf { it.steady || SystemClock.elapsedRealtime() - it.at < RECENT_MS }
        return heard?.toMediaNow(label(context, heard.packageName), active) ?: fromNotification(context)
    }

    private fun fromNotification(context: Context): MediaNow? {
        val shown = notified
        val recent = lastActiveAt?.let { SystemClock.elapsedRealtime() - it < RECENT_MS } == true
        val packageName = shown?.first ?: defaultPlayer.takeIf { active || recent } ?: return null
        return MediaNow(
            packageName = packageName,
            source = label(context, packageName),
            title = shown?.second,
            subtitle = shown?.third,
            art = null,
            playing = active,
            position = 0,
            positionAt = SystemClock.elapsedRealtime(),
            speed = 1f,
            duration = 0,
        )
    }

    /** Touche média envoyée au lecteur actif (KEYCODE_MEDIA_PLAY, _PAUSE, _NEXT…). */
    fun key(code: Int) {
        val context = appContext ?: return
        // Lecteur FYT : ses propres commandes d'abord, les touches média en secours
        if (!SyuMusic.command(context, code)) {
            context.getSystemService(AudioManager::class.java)?.run {
                dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
                dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
            }
        }
    }

    private fun label(context: Context, packageName: String): String = try {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        packageName
    }

    private fun musicActive(): Boolean = appContext?.getSystemService(AudioManager::class.java)?.isMusicActive == true
}
