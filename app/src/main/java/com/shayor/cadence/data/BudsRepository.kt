package com.shayor.cadence.data

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.reflect.Method

/**
 * Live view of the paired audio devices: connection state per profile, battery, and adapter status.
 * Everything here runs on the main thread (broadcasts, profile callbacks and UI calls all land there),
 * so the plain maps need no locking.
 */
@SuppressLint("MissingPermission") // Every call site is gated by hasPermission() via BtStatus.Ready.
class BudsRepository(context: Context) {

    private val context = context.applicationContext
    private val adapter: BluetoothAdapter? =
        this.context.getSystemService(BluetoothManager::class.java)?.adapter

    private val proxies = HashMap<Int, BluetoothProfile>()
    private val requested = HashSet<Int>()
    private val reportedBattery = HashMap<String, Int>()
    private var started = false

    // Read the real state up front so the first frame isn't a flash of the "Bluetooth off" screen.
    private val _status = MutableStateFlow(currentStatus())
    val status: StateFlow<BtStatus> = _status.asStateFlow()

    private val _devices = MutableStateFlow<List<AudioDevice>>(emptyList())
    val devices: StateFlow<List<AudioDevice>> = _devices.asStateFlow()

    private val audioProfiles: IntArray = buildList {
        add(BluetoothProfile.A2DP)
        add(BluetoothProfile.HEADSET)
        add(BluetoothProfile.HEARING_AID)
        if (Build.VERSION.SDK_INT >= 33) add(BluetoothProfile.LE_AUDIO)
    }.toIntArray()

    private val serviceListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            proxies[profile] = proxy
            refresh()
        }

        override fun onServiceDisconnected(profile: Int) {
            proxies.remove(profile)
            requested.remove(profile)
            refresh()
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == ACTION_BATTERY_LEVEL_CHANGED) {
                val device = IntentCompat.getParcelableExtra(
                    intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java,
                )
                val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                if (device != null) {
                    if (level in 0..100) reportedBattery[device.address] = level
                    else reportedBattery.remove(device.address)
                }
            }
            refresh()
        }
    }

    fun start() {
        if (started) return
        started = true
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_NAME_CHANGED)
            addAction(ACTION_ALIAS_CHANGED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            // Streaming starting or stopping, so the audio source shown follows what really plays.
            addAction(BluetoothA2dp.ACTION_PLAYING_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
            addAction(ACTION_LE_AUDIO_CONNECTION_STATE_CHANGED)
            addAction(ACTION_BATTERY_LEVEL_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        refresh()
    }

    fun stop() {
        if (!started) return
        started = false
        context.unregisterReceiver(receiver)
        proxies.forEach { (profile, proxy) -> runCatching { adapter?.closeProfileProxy(profile, proxy) } }
        proxies.clear()
        requested.clear()
    }

    private fun currentStatus(): BtStatus {
        val adapter = adapter
        return when {
            adapter == null -> BtStatus.Unsupported
            !hasPermission() -> BtStatus.NeedsPermission
            !adapter.isEnabled -> BtStatus.Off
            else -> BtStatus.Ready
        }
    }

    fun refresh() {
        val adapter = adapter
        val status = currentStatus()
        _status.value = status
        if (status != BtStatus.Ready || adapter == null) {
            _devices.value = emptyList()
            return
        }
        ensureProxies(adapter)
        val bonded = try {
            adapter.bondedDevices.orEmpty()
        } catch (_: SecurityException) {
            emptySet()
        }
        _devices.value = bonded.mapNotNull(::toAudioDevice).sortedWith(deviceOrder)
    }

    /**
     * Asks the audio profiles to connect or disconnect. Android reserves this for system apps on most
     * modern versions, so a false return means the caller should hand off to Bluetooth settings.
     */
    fun setConnected(address: String, connect: Boolean): Boolean {
        val device = runCatching { adapter?.getRemoteDevice(address) }.getOrNull() ?: return false
        val methodName = if (connect) "connect" else "disconnect"
        var accepted = false
        for (profile in audioProfiles) {
            val proxy = proxies[profile] ?: continue
            val ok = runCatching {
                proxy.javaClass.getMethod(methodName, BluetoothDevice::class.java)
                    .invoke(proxy, device) as? Boolean
            }.getOrNull() == true
            accepted = accepted || ok
        }
        if (accepted) refresh()
        return accepted
    }

    /**
     * Connects or drops only the media (A2DP) link, leaving calls and the earbuds' control link up.
     * With dual connection this moves the music between this phone and the earbuds' other device
     * without disconnecting. Same caveat as [setConnected]: false means Android refused.
     */
    fun setMediaConnected(address: String, connect: Boolean): Boolean {
        val device = runCatching { adapter?.getRemoteDevice(address) }.getOrNull() ?: return false
        val proxy = proxies[BluetoothProfile.A2DP] ?: return false
        val ok = runCatching {
            proxy.javaClass.getMethod(if (connect) "connect" else "disconnect", BluetoothDevice::class.java)
                .invoke(proxy, device) as? Boolean
        }.getOrNull() == true
        if (ok) refresh()
        return ok
    }

    fun bond(device: BluetoothDevice): Boolean = runCatching {
        if (device.bondState == BluetoothDevice.BOND_BONDED) {
            refresh()
            true
        } else {
            device.createBond()
        }
    }.getOrDefault(false)

    private fun hasPermission(): Boolean =
        Build.VERSION.SDK_INT < 31 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED

    private fun ensureProxies(adapter: BluetoothAdapter) {
        for (profile in audioProfiles) {
            if (profile in proxies || !requested.add(profile)) continue
            if (!adapter.getProfileProxy(context, serviceListener, profile)) requested.remove(profile)
        }
    }

    private fun toAudioDevice(device: BluetoothDevice): AudioDevice? {
        val link = linkState(device)
        val cls = device.bluetoothClass
        val name = runCatching { if (Build.VERSION.SDK_INT >= 30) device.alias else null }.getOrNull()
            ?: runCatching { device.name }.getOrNull()
            ?: device.address
        // Anything currently carrying audio counts; otherwise only real audio outputs.
        if (link == LinkState.Disconnected && !DeviceKinds.isAudioOutput(name, cls)) return null

        val battery = if (link == LinkState.Connected) {
            readBattery(device) ?: reportedBattery[device.address]
        } else {
            null
        }
        // Match on the buds' own advertised name so a renamed alias still works.
        val remoteName = runCatching { device.name }.getOrNull().orEmpty()
        val onePlus = onePlusBuds4.containsMatchIn(remoteName) || onePlusBuds4.containsMatchIn(name)
        val media = runCatching { proxies[BluetoothProfile.A2DP]?.getConnectionState(device) }.getOrNull() == BluetoothProfile.STATE_CONNECTED
        val streaming = media && runCatching { (proxies[BluetoothProfile.A2DP] as? BluetoothA2dp)?.isA2dpPlaying(device) }.getOrNull() == true
        return AudioDevice(device.address, name, kindOf(name, cls?.deviceClass), link, battery, onePlus, media, streaming)
    }

    fun remoteDevice(address: String): BluetoothDevice? =
        runCatching { adapter?.getRemoteDevice(address) }.getOrNull()

    private fun linkState(device: BluetoothDevice): LinkState {
        var best = LinkState.Disconnected
        for (profile in audioProfiles) {
            val proxy = proxies[profile] ?: continue
            val state = when (runCatching { proxy.getConnectionState(device) }.getOrNull()) {
                BluetoothProfile.STATE_CONNECTED -> LinkState.Connected
                BluetoothProfile.STATE_CONNECTING -> LinkState.Connecting
                BluetoothProfile.STATE_DISCONNECTING -> LinkState.Disconnecting
                else -> LinkState.Disconnected
            }
            if (state > best) best = state
        }
        return best
    }

    // BluetoothDevice#getBatteryLevel is hidden but readable on most builds; it's the same number the
    // status bar shows. Broadcast updates fill in when reflection is blocked.
    private val batteryMethod: Method? by lazy {
        runCatching { BluetoothDevice::class.java.getMethod("getBatteryLevel") }.getOrNull()
    }

    private fun readBattery(device: BluetoothDevice): Int? =
        runCatching { batteryMethod?.invoke(device) as? Int }.getOrNull()?.takeIf { it in 0..100 }

    private companion object {
        const val ACTION_BATTERY_LEVEL_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        const val EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"
        const val ACTION_ALIAS_CHANGED = "android.bluetooth.device.action.ALIAS_CHANGED"
        const val ACTION_LE_AUDIO_CONNECTION_STATE_CHANGED =
            "android.bluetooth.action.LE_AUDIO_CONNECTION_STATE_CHANGED"

        // "OnePlus Buds 4" only: Nord Buds 4 and Buds Pro 4 use different command payloads.
        val onePlusBuds4 = Regex("(?i)\\boneplus buds 4(?![0-9])")

        val deviceOrder = compareByDescending<AudioDevice> { it.link }.thenBy { it.name.lowercase() }

        fun kindOf(name: String, deviceClass: Int?) = DeviceKinds.kindOf(name, deviceClass)
    }
}

/** Guesses what a Bluetooth device is, from its name first and its declared class second. */
internal object DeviceKinds {
        private val earbudsHint = Regex(
            "(?i)bud|pod|tws|earbud|\\bear ?[(\\d]|liberty|elite|wf-|true wireless|in-?ear|\\bfree\\b",
        )
        private val headphonesHint = Regex("(?i)wh-|headphone|\\bqc ?(\\d|ultra)|over-?ear|momentum|studio|\\bmax\\b")
        private val carHint = Regex("(?i)\\b(car|auto|sync|uconnect|carplay|my ?car)\\b")
        private val speakerHint = Regex("(?i)speaker|soundlink|\\bflip|\\bcharge|boom|sonos|\\becho\\b")

        /** Audio outputs only: earbuds, headphones, speakers, car audio. Never phones, PCs, watches. */
        fun isAudioOutput(name: String, cls: BluetoothClass?): Boolean {
            if (cls?.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO) return true
            if (cls?.hasService(BluetoothClass.Service.AUDIO) == true &&
                cls.majorDeviceClass != BluetoothClass.Device.Major.PHONE &&
                cls.majorDeviceClass != BluetoothClass.Device.Major.COMPUTER
            ) return true
            // LE-only buds often report no class at all; fall back to the name.
            return (cls == null || cls.majorDeviceClass == BluetoothClass.Device.Major.UNCATEGORIZED) &&
                kindOf(name, null) != DeviceKind.Other
        }

        fun kindOf(name: String, deviceClass: Int?): DeviceKind = when {
            earbudsHint.containsMatchIn(name) -> DeviceKind.Earbuds
            headphonesHint.containsMatchIn(name) -> DeviceKind.Headphones
            carHint.containsMatchIn(name) -> DeviceKind.Car
            speakerHint.containsMatchIn(name) -> DeviceKind.Speaker
            else -> when (deviceClass) {
                BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO,
                BluetoothClass.Device.AUDIO_VIDEO_HANDSFREE -> DeviceKind.Car
                BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER,
                BluetoothClass.Device.AUDIO_VIDEO_PORTABLE_AUDIO,
                BluetoothClass.Device.AUDIO_VIDEO_HIFI_AUDIO -> DeviceKind.Speaker
                BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES -> DeviceKind.Headphones
                BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET -> DeviceKind.Earbuds
                else -> DeviceKind.Other
            }
        }
}
