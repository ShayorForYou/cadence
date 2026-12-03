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
import kotlin.math.min
import kotlin.math.sin

/** Media volume, play state, transport keys and the "find my earbuds" chime. Main thread only. */
class AudioController(context: Context) {

    private val context = context.applicationContext
    private val audio = this.context.getSystemService(AudioManager::class.java)
    private val main = Handler(Looper.getMainLooper())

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

    fun startFind() {
        if (track != null) return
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
                    play()
                }
        }.getOrNull() ?: return
        track = t
        _finding.value = true
        main.postDelayed(autoStop, CHIME_REPEATS * PATTERN_MS)
    }

    fun stopFind() {
        main.removeCallbacks(autoStop)
        track?.let {
            runCatching { it.stop() }
            it.release()
        }
        track = null
        _finding.value = false
    }

    /** Three bright rising chirps then a rest; loud enough to hear across a room, never harsh. */
    private fun chimePattern(): ShortArray {
        val out = ShortArray((SAMPLE_RATE * PATTERN_MS / 1000).toInt())
        fun chirp(startSec: Double, seconds: Double, from: Double, to: Double) {
            val offset = (startSec * SAMPLE_RATE).toInt()
            val n = (seconds * SAMPLE_RATE).toInt()
            var phase = 0.0
            for (i in 0 until n) {
                val t = i.toDouble() / n
                phase += 2 * PI * (from + (to - from) * t) / SAMPLE_RATE
                val envelope = min(1.0, min(t, 1 - t) * 14) // soft attack and release, no clicks
                out[offset + i] = (sin(phase) * envelope * 0.85 * Short.MAX_VALUE).toInt().toShort()
            }
        }
        chirp(0.00, 0.14, 2000.0, 3100.0)
        chirp(0.20, 0.14, 2000.0, 3100.0)
        chirp(0.40, 0.24, 2500.0, 3600.0)
        return out
    }

    private companion object {
        const val SAMPLE_RATE = 44_100
        const val PATTERN_MS = 1_200L
        const val CHIME_REPEATS = 8
    }
}
