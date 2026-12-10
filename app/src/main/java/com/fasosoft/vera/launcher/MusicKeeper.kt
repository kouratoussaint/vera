package com.fasosoft.vera.launcher

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.feature.launcher.KeepMusicPlaying
import com.fasosoft.vera.service.ConversationState
import com.fasosoft.vera.service.ListeningState
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.DiagnosticLog

/**
 * Garde la musique en lecture quand le conducteur quitte le lecteur pour l'accueil de Vera
 * (option « Garder la musique en lecture au retour sur l'accueil », active par défaut).
 * Suit l'état de lecture donné par [MediaState] ; relance une fois, par la session média du
 * lecteur, une musique arrêtée au moment du retour sur l'accueil. Note dans le journal ce qui
 * s'est passé (nom du lecteur et délais seulement), pour comprendre les lecteurs récalcitrants.
 */
object MusicKeeper {
    private const val RESUME_DELAY_MS = 600L
    private const val VERA_CONTROL_MS = 2_000L
    private const val LOG_WINDOW_MS = 10_000L

    private val keep = KeepMusicPlaying()
    private val handler = Handler(Looper.getMainLooper())
    private val resume = Runnable {
        if (!playing && source != null) {
            DiagnosticLog.info(Area.APP, "Musique : relance de $source")
            MediaState.transport?.play() ?: LegacyPlayer.key(KeyEvent.KEYCODE_MEDIA_PLAY)
        }
    }
    private var source: String? = null
    private var playing = false
    private var pausedAt: Long? = null
    private var pausedByVera = false
    private var veraAt: Long? = null
    private var shownAt: Long? = null
    private var enabled = false

    /** Le conducteur vient d'agir sur la musique depuis Vera (lecture, pause, piste). */
    fun veraControlled() {
        veraAt = SystemClock.elapsedRealtime()
    }

    /** Nouvel état de lecture de la session suivie ([packageName] null : aucune session). */
    fun onPlayback(packageName: String?, nowPlaying: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (packageName == null && playing) {
            // Lecteur sans session (v0.21) qui s'arrête : son nom est gardé pour le relancer
            paused(now)
            playing = false
            return
        }
        if (packageName != source) {
            shownAt?.takeIf { playing && now - it <= LOG_WINDOW_MS }?.let {
                DiagnosticLog.info(Area.APP, "Musique : session de $source fermée ${now - it} ms après l'accueil")
            }
            source = packageName
            playing = nowPlaying
            return
        }
        if (playing && !nowPlaying) paused(now)
        playing = nowPlaying
    }

    /** L'accueil de Vera (lanceur) passe devant. */
    fun homeShown(context: Context, keepMusic: Boolean) {
        val now = SystemClock.elapsedRealtime()
        shownAt = now
        enabled = keepMusic
        val since = pausedAt?.let { now - it }
        val musicActive = context.getSystemService(AudioManager::class.java)?.isMusicActive == true
        val recent = since != null && since <= LOG_WINDOW_MS
        if (playing || musicActive || recent) {
            val state = if (playing) "en lecture" else "à l'arrêt" + (since?.let { " depuis $it ms" } ?: "")
            val access = if (MediaState.hasAccess(context)) "" else ", accès aux notifications non accordé"
            DiagnosticLog.info(
                Area.APP,
                "Musique : accueil affiché, ${source ?: "aucune session"} $state, son actif : $musicActive$access",
            )
        }
        if (keep.onHomeShown(now, keepMusic, playing, pausedAt, pausedByVera)) resumeSoon()
    }

    /** L'accueil n'est plus devant. */
    fun homeHidden() {
        shownAt = null
        keep.onHomeHidden()
        handler.removeCallbacks(resume)
    }

    private fun paused(now: Long) {
        pausedAt = now
        pausedByVera = veraBusy(now)
        shownAt?.takeIf { now - it <= LOG_WINDOW_MS }?.let {
            val cause = if (pausedByVera) " (Vera parlait ou a été touchée)" else ""
            DiagnosticLog.info(Area.APP, "Musique : $source en pause ${now - it} ms après l'accueil$cause")
        }
        if (keep.onPaused(now, enabled, pausedByVera)) resumeSoon()
    }

    private fun resumeSoon() {
        handler.removeCallbacks(resume)
        handler.postDelayed(resume, RESUME_DELAY_MS)
    }

    private fun veraBusy(now: Long): Boolean {
        val touched = veraAt?.let { now - it <= VERA_CONTROL_MS } == true
        return touched ||
            ConversationState.speaking.value ||
            ConversationState.inProgress.value ||
            VeraState.listening.value != ListeningState.Idle
    }
}
