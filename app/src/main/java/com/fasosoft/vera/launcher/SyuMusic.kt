package com.fasosoft.vera.launcher

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.InputGuard
import com.fasosoft.vera.core.support.RateGate
import com.fasosoft.vera.device.UnitMedia
import com.fasosoft.vera.support.DiagnosticLog

/** Morceau annoncé par le lecteur de l'autoradio : gardé en mémoire seulement, jamais enregistré. */
data class PlayerTrack(
    val packageName: String,
    val title: String?,
    val artist: String?,
    val playing: Boolean?,
    val position: Long,
    val duration: Long,
    val at: Long = SystemClock.elapsedRealtime(),
    /** État envoyé à chaque changement (radio, Bluetooth du service FYT, v0.37) : il vaut jusqu'au suivant. */
    val steady: Boolean = false,
) {
    /**
     * Joue-t-il à l'instant [now] ? Le lecteur se manifeste chaque seconde en lecture : passé
     * quelques secondes de silence, son dernier état ne vaut plus et [active] (son d'Android) décide.
     */
    fun playingAt(now: Long, active: Boolean): Boolean = if (steady || now - at < LIVE_MS) playing ?: active else active

    private companion object {
        const val LIVE_MS = 5_000L
    }
}

/** Bloc musique d'après le morceau annoncé ; sans état connu, [active] dit si du son joue. */
fun PlayerTrack.toMediaNow(source: String, active: Boolean): MediaNow {
    val isPlaying = playingAt(SystemClock.elapsedRealtime(), active)
    return MediaNow(
        packageName = packageName,
        source = source,
        title = title,
        subtitle = artist,
        art = null,
        playing = isPlaying,
        position = position,
        positionAt = at,
        speed = if (isPlaying) 1f else 0f,
        duration = duration.takeIf { it > position } ?: 0,
    )
}

/**
 * Lecteur de l'autoradio FYT (v0.32). com.syu.music ne publie ni session média ni titre dans sa
 * notification : il envoie le morceau au lanceur par défaut, en démarrant chez lui un service
 * d'action « com.fyt.launcher.music » (titre, artiste, état, position, environ une fois par
 * seconde). Vera, lanceur par défaut, reçoit donc ce message ([SyuMusicService]). Les diffusions
 * « metachanged » de certains lecteurs sont écoutées aussi. On le pilote par ses propres actions
 * (com.syu.music.next, .prev, .playpause), les touches média restant le secours.
 */
object SyuMusic {
    const val PACKAGE = "com.syu.music"
    const val ACTION_LAUNCHER = "com.fyt.launcher.music"
    private val BROADCASTS = listOf(
        "com.syu.music.metachanged",
        "com.android.music.metachanged",
        "com.android.music.playstatechanged",
    )
    private val TITLE_KEYS = listOf("title", "track", "music_title", "android.intent.extra.TITLE")
    private val ARTIST_KEYS = listOf("play_artist", "artist", "music_artist", "android.intent.extra.ARTIST")
    private val STATE_KEYS = listOf("play_state", "playing", "isPlaying")
    private val POSITION_KEYS = listOf("play_cur", "position")
    private val DURATION_KEYS = listOf("play_total", "duration")
    private val COMMANDS = mapOf(
        KeyEvent.KEYCODE_MEDIA_NEXT to "$PACKAGE.next",
        KeyEvent.KEYCODE_MEDIA_PREVIOUS to "$PACKAGE.prev",
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE to "$PACKAGE.playpause",
    )

    @Volatile
    var track: PlayerTrack? = null
        private set
    private var onChange: () -> Unit = {}
    private val heard = mutableSetOf<String>()

    /** v0.41 : le lecteur parle environ une fois par seconde ; au-delà de 20 messages par seconde, on ignore. */
    private val gate = RateGate(MAX_PER_SECOND, SECOND_MS)
    private var floodLogged = false
    private var receiver: BroadcastReceiver? = null

    /** Écoute les diffusions des lecteurs ; [changed] redessine le bloc musique. */
    fun attach(context: Context, changed: () -> Unit) {
        onChange = changed
        if (receiver == null) {
            val r = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) = received(intent, "diffusion")
            }
            val filter = IntentFilter().apply { BROADCASTS.forEach(::addAction) }
            runCatching {
                ContextCompat.registerReceiver(context, r, filter, ContextCompat.RECEIVER_EXPORTED)
            }.onSuccess {
                receiver =
                    r
            }
        }
        DiagnosticLog.info(Area.APP, "Musique : ${homeLine(context)}")
    }

    fun detach(context: Context) {
        try {
            receiver?.let(context::unregisterReceiver)
        } catch (_: IllegalArgumentException) {
            // Déjà désinscrit
        }
        receiver = null
        onChange = {}
    }

    /** Message du lecteur (service ou diffusion) : seuls titre, artiste, état et position sont lus. */
    fun received(intent: Intent, via: String) {
        // Message mal formé (extras illisibles) ou rythme anormal : ignoré
        val extras = runCatching { intent.extras?.also { it.size() } }.getOrNull()
        if (extras == null || flooded(via)) return

        @Suppress("DEPRECATION")
        val read = parse(InputGuard.text(intent.getStringExtra("package")) ?: PACKAGE) { key -> extras.get(key) }
        if (heard.add(via)) {
            DiagnosticLog.info(
                Area.APP,
                "Musique : $PACKAGE parle à Vera ($via, ${intent.action}), titre lu : ${read.title != null}",
            )
        }
        track = read
        onChange()
    }

    /** Vrai si les messages arrivent à un rythme anormal (une ligne au journal, la première fois). */
    private fun flooded(via: String): Boolean {
        val flooded = !gate.allow(SystemClock.elapsedRealtime())
        if (flooded && !floodLogged) DiagnosticLog.warn(Area.APP, "Musique : rythme anormal ($via), messages ignorés")
        floodLogged = floodLogged || flooded
        return flooded
    }

    /**
     * Morceau lu dans les extras ([value] donne l'extra d'une clé) ; « Unknown » vaut sans titre.
     * v0.41 : textes coupés à 200 caractères, durées entre 0 et 24 h.
     */
    fun parse(packageName: String, value: (String) -> Any?): PlayerTrack {
        fun text(keys: List<String>) = keys.firstNotNullOfOrNull { key ->
            InputGuard.text(value(key)?.toString())?.takeIf { !it.contains("unknown", ignoreCase = true) }
        }
        fun number(keys: List<String>) =
            InputGuard.millis(keys.firstNotNullOfOrNull { (value(it) as? Number)?.toLong() } ?: 0L)
        val title = text(TITLE_KEYS) ?: fileName(value("play_path")?.toString())
        return PlayerTrack(
            packageName = packageName,
            title = title,
            artist = text(ARTIST_KEYS),
            playing = STATE_KEYS.firstNotNullOfOrNull { value(it) as? Boolean },
            position = number(POSITION_KEYS),
            duration = number(DURATION_KEYS),
        )
    }

    /** Nom du fichier sans dossier ni extension, quand le morceau n'a pas de titre. */
    fun fileName(path: String?): String? =
        InputGuard.text(path?.takeLast(MAX_PATH)?.substringAfterLast('/')?.substringBeforeLast('.'))

    /**
     * Morceau annoncé par une autre source de l'autoradio (radio, musique du téléphone, v0.37) :
     * il remplace le précédent, comme un message du lecteur.
     */
    fun report(source: PlayerTrack?) {
        track = source
        onChange()
    }

    /** Commande envoyée au lecteur FYT ; faux s'il ne l'a pas prise (les touches média prennent le relais). */
    fun command(context: Context, keyCode: Int): Boolean {
        val source = track?.packageName
        val action = COMMANDS[keyCode]
        return when {
            source != PACKAGE -> UnitMedia.command(source, keyCode)
            action == null -> false
            else -> start(context, action)
        }
    }

    private fun start(context: Context, action: String): Boolean = try {
        context.startService(Intent(action).setPackage(PACKAGE)) != null
    } catch (_: RuntimeException) {
        false // service absent ou démarrage refusé
    }

    private const val MAX_PER_SECOND = 20
    private const val SECOND_MS = 1_000L
    private const val MAX_PATH = 1_024

    private fun homeLine(context: Context): String {
        val home = context.packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.MATCH_DEFAULT_ONLY,
        )?.activityInfo?.packageName
        return if (home == context.packageName) {
            "Vera est le lanceur par défaut, le lecteur $PACKAGE peut lui donner ses titres"
        } else {
            "lanceur par défaut : $home ; le lecteur $PACKAGE ne donne ses titres qu'au lanceur par défaut"
        }
    }
}

/**
 * Service démarré par com.syu.music pour donner le morceau au lanceur. Il reste exporté (le lecteur
 * n'a aucune permission à présenter) : les extras sont seulement lus, vérifiés, jamais gardés.
 */
class SyuMusicService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val idleStop = Runnable { stopSelf() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == SyuMusic.ACTION_LAUNCHER) SyuMusic.received(intent, "service du lanceur")
        // Le lecteur écrit chaque seconde : le service reste là tant qu'il parle
        handler.removeCallbacks(idleStop)
        handler.postDelayed(idleStop, IDLE_STOP_MS)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(idleStop)
        super.onDestroy()
    }

    private companion object {
        const val IDLE_STOP_MS = 30_000L
    }
}
