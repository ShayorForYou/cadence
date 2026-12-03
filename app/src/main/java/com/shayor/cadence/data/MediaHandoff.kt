package com.shayor.cadence.data

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/**
 * Remembers when this phone's media link to the earbuds was switched away to their other device,
 * so it is never left off by accident. With the media link off, anything played on this phone
 * comes out of its speaker, so as soon as something plays here the link is put back.
 *
 * Cadence's screen does this while it's open; [Guard] does it from the always-bound notification
 * listener, so it still works after Android has closed Cadence.
 */
object MediaHandoff {
    private const val PREFS = "cadence"
    private const val KEY_ADDRESS = "handoff_address"
    private const val KEY_AT = "handoff_at"

    /** Players that resume by themselves when the link drops are paused by the screen meanwhile. */
    const val SETTLE_MS = 9_000L

    fun markAway(context: Context, address: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_ADDRESS, address).putLong(KEY_AT, SystemClock.elapsedRealtime()).apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_ADDRESS).remove(KEY_AT).apply()
    }

    /** The earbuds switched away from, once the settling window has passed; else null. */
    private fun awaySettled(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val address = prefs.getString(KEY_ADDRESS, null) ?: return null
        val at = prefs.getLong(KEY_AT, 0L)
        val now = SystemClock.elapsedRealtime()
        // A reboot resets the clock; treat an "at" from the future as long settled.
        return address.takeIf { at > now || now - at >= SETTLE_MS }
    }

    /** Watches playback while bound; puts the media link back when this phone starts playing. */
    @SuppressLint("MissingPermission") // Only acts with BLUETOOTH_CONNECT; failures are swallowed.
    class Guard(private val context: Context, private val listener: ComponentName) {
        private val main = Handler(Looper.getMainLooper())
        private val audio = context.getSystemService(AudioManager::class.java)
        private val sessions = context.getSystemService(MediaSessionManager::class.java)
        private val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        private var a2dp: BluetoothA2dp? = null

        private val profileListener = object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                a2dp = proxy as? BluetoothA2dp
                check()
            }
            override fun onServiceDisconnected(profile: Int) { a2dp = null }
        }

        private val checkRunnable = Runnable { check() }
        private val playback = object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
                main.removeCallbacks(checkRunnable)
                main.postDelayed(checkRunnable, 250)
            }
        }

        fun start() {
            runCatching { adapter?.getProfileProxy(context, profileListener, BluetoothProfile.A2DP) }
            audio?.registerAudioPlaybackCallback(playback, main)
        }

        fun stop() {
            main.removeCallbacks(checkRunnable)
            audio?.unregisterAudioPlaybackCallback(playback)
            a2dp?.let { runCatching { adapter?.closeProfileProxy(BluetoothProfile.A2DP, it) } }
            a2dp = null
        }

        private fun playingHere(): Boolean =
            audio?.isMusicActive == true || runCatching {
                sessions?.getActiveSessions(listener).orEmpty().any { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            }.getOrDefault(false)

        private fun check() {
            val address = awaySettled(context) ?: return
            val proxy = a2dp ?: return
            val device: BluetoothDevice = runCatching { adapter?.getRemoteDevice(address) }.getOrNull() ?: return
            if (runCatching { proxy.getConnectionState(device) }.getOrNull() == BluetoothProfile.STATE_CONNECTED) {
                clear(context) // already back (reconnected, or switched back elsewhere)
                return
            }
            if (!playingHere()) return
            val ok = runCatching {
                proxy.javaClass.getMethod("connect", BluetoothDevice::class.java).invoke(proxy, device) as? Boolean
            }.getOrNull() == true
            if (ok) clear(context)
        }
    }
}
