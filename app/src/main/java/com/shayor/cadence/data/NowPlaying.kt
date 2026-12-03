package com.shayor.cadence.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Exists so Android lets Cadence see which song or video is playing (Notification access is the
 * system's gate for media sessions). Cadence never reads notifications. Because Android keeps it
 * bound, it also hosts [MediaHandoff.Guard], which puts the earbuds' media link back if this phone
 * starts playing after a switch to their other device, even with Cadence closed.
 */
class MediaAccessService : NotificationListenerService() {
    private var guard: MediaHandoff.Guard? = null

    override fun onListenerConnected() {
        guard?.stop()
        guard = MediaHandoff.Guard(this, ComponentName(this, MediaAccessService::class.java)).also { it.start() }
    }

    override fun onListenerDisconnected() {
        guard?.stop()
        guard = null
    }

    override fun onDestroy() {
        guard?.stop()
        guard = null
        super.onDestroy()
    }
}

data class Track(
    val title: String,
    val artist: String?,
    val app: String?,
    val art: Bitmap?,
    val playing: Boolean,
)

/**
 * What's playing on the phone, from the active media sessions. Event-driven (session and
 * metadata callbacks), started only while Cadence is on screen. Main thread only.
 */
class NowPlaying(context: Context) {
    private val context = context.applicationContext
    private val sessions = this.context.getSystemService(MediaSessionManager::class.java)
    private val listener = ComponentName(this.context, MediaAccessService::class.java)
    private val main = Handler(Looper.getMainLooper())

    private val _track = MutableStateFlow<Track?>(null)
    val track: StateFlow<Track?> = _track.asStateFlow()

    private val _access = MutableStateFlow(hasAccess())
    val access: StateFlow<Boolean> = _access.asStateFlow()

    private var controller: MediaController? = null
    private var started = false

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            // A paused session may give way to another that just started.
            if (state?.state != PlaybackState.STATE_PLAYING) pick() else publish()
        }
        override fun onSessionDestroyed() = pick()
    }

    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { pick() }

    fun hasAccess(): Boolean = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    /** Opens Android's Notification access screen, at Cadence's own switch where supported. */
    fun accessSettingsIntent(): Intent =
        if (Build.VERSION.SDK_INT >= 30) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listener.flattenToString())
        } else {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun start() {
        _access.value = hasAccess()
        if (started || !_access.value) return
        val ok = runCatching { sessions?.addOnActiveSessionsChangedListener(sessionsChanged, listener, main) }.isSuccess
        if (!ok) return
        started = true
        pick()
    }

    fun stop() {
        if (!started) return
        started = false
        runCatching { sessions?.removeOnActiveSessionsChangedListener(sessionsChanged) }
        controller?.unregisterCallback(controllerCallback)
        controller = null
    }

    /** The playing session wins; else the most recent one. */
    private fun pick() {
        val all = runCatching { sessions?.getActiveSessions(listener) }.getOrNull().orEmpty()
        val best = all.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: all.firstOrNull()
        if (best?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(controllerCallback)
            controller = best
            best?.registerCallback(controllerCallback, main)
        }
        publish()
    }

    private fun publish() {
        val c = controller
        val meta = c?.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        if (c == null || title.isNullOrBlank()) {
            _track.value = null
            return
        }
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
        val art = (meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON))?.let(::small)
        val app = runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(c.packageName, 0)).toString()
        }.getOrNull()
        _track.value = Track(title, artist?.takeIf { it.isNotBlank() }, app, art, c.playbackState?.state == PlaybackState.STATE_PLAYING)
    }

    /** Artwork only ever shows small; keep memory low. */
    private fun small(b: Bitmap): Bitmap {
        val max = 192
        if (b.width <= max && b.height <= max) return b
        val scale = max.toFloat() / maxOf(b.width, b.height)
        return Bitmap.createScaledBitmap(b, (b.width * scale).toInt().coerceAtLeast(1), (b.height * scale).toInt().coerceAtLeast(1), true)
    }

    // Controls go straight to the playing app; false means "no session, use a media key".
    fun togglePlay(): Boolean = controller?.let { c ->
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause() else c.transportControls.play()
        true
    } ?: false

    private fun allSessions(): List<MediaController>? =
        if (!hasAccess()) null else runCatching { sessions?.getActiveSessions(listener) }.getOrNull()

    /** Whether any app's media session is playing; null without notification access. */
    fun anyPlaying(): Boolean? = allSessions()?.any { it.playbackState?.state == PlaybackState.STATE_PLAYING }

    /** Pauses every playing session (not just the one shown); false without notification access. */
    fun pauseAll(): Boolean {
        val all = allSessions() ?: return false
        all.filter { it.playbackState?.state == PlaybackState.STATE_PLAYING }.forEach { it.transportControls.pause() }
        return true
    }

    fun play(): Boolean = controller?.let { it.transportControls.play(); true } ?: false
    fun pause(): Boolean = controller?.let { it.transportControls.pause(); true } ?: false

    fun next(): Boolean = controller?.let { it.transportControls.skipToNext(); true } ?: false
    fun previous(): Boolean = controller?.let { it.transportControls.skipToPrevious(); true } ?: false
}
