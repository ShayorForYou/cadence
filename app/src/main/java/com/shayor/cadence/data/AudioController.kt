package com.shayor.cadence.data

import android.content.Context
import android.database.ContentObserver
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/** Media volume, play state, transport keys and the "find my earbuds" chime. Main thread only. */
class AudioController(context: Context) {

    private val context = context.applicationContext
    private val audio = this.context.getSystemService(AudioManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val prefs = this.context.getSharedPreferences("cadence_audio", Context.MODE_PRIVATE)

    val maxVolume: Int = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

    private val _volume = MutableStateFlow(audio.getStreamVolume(AudioManager.STREAM_MUSIC))
    val volume: StateFlow<Int> = _volume.asStateFlow()

    private val _playing = MutableStateFlow(audio.isMusicActive)
    val playing: StateFlow<Boolean> = _playing.asStateFlow()

    /** Ticks on every change to any app's playback, including muted or speaker-only players. */
    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes.asStateFlow()

    private val _finding = MutableStateFlow(false)
    val finding: StateFlow<Boolean> = _finding.asStateFlow()

    private val volumeObserver = object : ContentObserver(main) {
        override fun onChange(selfChange: Boolean) {
            _volume.value = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        }
    }

    private val syncPlaying = Runnable { _playing.value = audio.isMusicActive }
    /** isMusicActive lags a pause by up to a few seconds (the player drains), so re-read until it settles. */
    private val resyncDelays = longArrayOf(150, 600, 1_500, 3_000)

    private val playbackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
            main.removeCallbacks(syncPlaying)
            resyncDelays.forEach { main.postDelayed(syncPlaying, it) }
            _changes.value++
        }
    }

    fun start() {
        // A chime that never got to put the volume back (the app was killed mid-ring): do it now.
        if (prefs.contains(KEY_VOLUME_BEFORE)) {
            setVolume(prefs.getInt(KEY_VOLUME_BEFORE, 0))
            prefs.edit().remove(KEY_VOLUME_BEFORE).apply()
        }
        context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, volumeObserver)
        audio.registerAudioPlaybackCallback(playbackCallback, main)
        sync()
    }

    fun stop() {
        stopFind()
        main.removeCallbacks(syncPlaying)
        context.contentResolver.unregisterContentObserver(volumeObserver)
        audio.unregisterAudioPlaybackCallback(playbackCallback)
    }

    fun sync() {
        _volume.value = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        _playing.value = audio.isMusicActive
    }

    /** Read straight from Android, for decisions that can't use the settling [playing] value. */
    fun musicActiveNow(): Boolean = audio.isMusicActive

    /** Android has the earbuds' media output in place, so media will play there, not the speaker. */
    fun hasA2dpOutput(): Boolean = runCatching {
        audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
    }.getOrDefault(false)

    fun setVolume(level: Int) {
        val clamped = level.coerceIn(0, maxVolume)
        runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0) }
        _volume.value = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
    }

    fun mediaKey(keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
    }

    // --- Find my earbuds -------------------------------------------------------------------------

    private var track: AudioTrack? = null
    private val autoStop = Runnable { stopFind() }
    private val pattern: ShortArray by lazy { chimePattern() }

    /** The media volume to put back when a [loud] chime ends. */
    private var volumeBefore: Int? = null
    private var panLeft = 1f
    private var panRight = 1f
    private var swellFrom = 0L

    /** Raises a loud chime from a whisper to full over [SWELL_MS], evenly to the ear. */
    private val swell = object : Runnable {
        override fun run() {
            val t = ((SystemClock.uptimeMillis() - swellFrom).toFloat() / SWELL_MS).coerceIn(0f, 1f)
            gain(SWELL_START * Math.pow((1.0 / SWELL_START), t.toDouble()).toFloat())
            if (t < 1f) main.postDelayed(this, 60)
        }
    }

    @Suppress("DEPRECATION") // the one call that both pans and scales a mono track
    private fun gain(level: Float) {
        track?.setStereoVolume(panLeft * level, panRight * level)
    }

    /**
     * Plays the chime through whatever takes this phone's media. [right] sends it to one side only
     * (true the right earbud, false the left). [loud] is for finding an earbud: the media volume
     * goes right up for as long as it plays (and back when it stops), while the chime itself
     * starts as a whisper and swells to full, so it never arrives all at once. Returns false if it
     * couldn't start.
     */
    fun startFind(right: Boolean? = null, loud: Boolean = false): Boolean {
        if (track != null) return true
        val pcm = pattern
        val t = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA) // media routes to the earbuds
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()
                .apply {
                    write(pcm, 0, pcm.size)
                    setLoopPoints(0, pcm.size, CHIME_REPEATS - 1)
                }
        }.getOrNull() ?: return false
        track = t
        panLeft = if (right == true) 0f else 1f
        panRight = if (right == false) 0f else 1f
        if (loud) {
            gain(SWELL_START)
            volumeBefore = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            // Kept on disk too, so a chime cut short by the app being killed is undone at next start.
            prefs.edit().putInt(KEY_VOLUME_BEFORE, volumeBefore ?: 0).apply()
            setVolume(maxVolume)
            swellFrom = SystemClock.uptimeMillis()
            main.post(swell)
        } else {
            gain(1f)
        }
        t.play()
        _finding.value = true
        main.postDelayed(autoStop, CHIME_MS)
        return true
    }

    /** Brings a loud chime back down to the volume it found, and keeps it playing (a bud went into an ear). */
    fun softenFind() {
        val before = volumeBefore ?: return
        main.removeCallbacks(swell)
        setVolume(before)
        prefs.edit().remove(KEY_VOLUME_BEFORE).apply()
        volumeBefore = null
        gain(1f)
    }

    fun stopFind() {
        main.removeCallbacks(autoStop)
        main.removeCallbacks(swell)
        track?.let {
            runCatching { it.stop() }
            it.release()
        }
        track = null
        volumeBefore?.let {
            setVolume(it)
            prefs.edit().remove(KEY_VOLUME_BEFORE).apply()
        }
        volumeBefore = null
        _finding.value = false
    }

    /**
     * Cadence's own call, built to be found by: two quick rising notes, then a long high one that
     * trembles, and a short rest. Each note is a full-bodied tone (the pitch with its third and
     * fifth overtones, and a twin a hair sharp so it shimmers) held at strength, where a bell
     * would fade. It sits around 2 to 3 kHz, where hearing is keenest and a tiny earbud speaker
     * is at its loudest.
     */
    private fun chimePattern(): ShortArray {
        val n = (SAMPLE_RATE * PATTERN_MS / 1000).toInt()
        val mix = DoubleArray(n)
        fun note(startSec: Double, seconds: Double, freq: Double, tremble: Boolean) {
            val offset = (startSec * SAMPLE_RATE).toInt()
            val length = (seconds * SAMPLE_RATE).toInt()
            for (i in 0 until min(length, n - offset)) {
                val t = i.toDouble() / SAMPLE_RATE
                val envelope = min(1.0, min(t / 0.004, (seconds - t) / 0.03)) // quick on, clean off, no clicks
                val wobble = if (tremble) 0.72 + 0.28 * sin(2 * PI * 13 * t) else 1.0
                val tone = sin(2 * PI * freq * t) +
                    0.33 * sin(2 * PI * freq * 3 * t) +
                    0.20 * sin(2 * PI * freq * 5 * t) +
                    0.50 * sin(2 * PI * freq * 1.004 * t)
                mix[offset + i] += tone * envelope * wobble
            }
        }
        note(0.00, 0.11, 2093.0, tremble = false)
        note(0.15, 0.11, 2637.0, tremble = false)
        note(0.30, 0.55, 3136.0, tremble = true)
        val peak = mix.maxOf { abs(it) }.coerceAtLeast(1e-9)
        return ShortArray(n) { (mix[it] / peak * 0.95 * Short.MAX_VALUE).toInt().toShort() }
    }

    companion object {
        private const val SAMPLE_RATE = 44_100
        private const val KEY_VOLUME_BEFORE = "volume_before_chime"
        private const val PATTERN_MS = 1_200L
        private const val CHIME_REPEATS = 16
        /** How long the chime plays before it stops on its own. */
        const val CHIME_MS = CHIME_REPEATS * PATTERN_MS
        /** A loud chime starts at this share of full and takes this long to get there. */
        private const val SWELL_START = 0.15f
        private const val SWELL_MS = 6_000L
    }
}
