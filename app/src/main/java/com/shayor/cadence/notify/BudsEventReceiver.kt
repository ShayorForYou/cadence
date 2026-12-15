package com.shayor.cadence.notify

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.shayor.cadence.data.oneplus.LiveSession
import com.shayor.cadence.data.oneplus.NoiseMode
import com.shayor.cadence.data.oneplus.OnePlusQuick
import com.shayor.cadence.data.oneplus.Pod
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val work = CoroutineScope(SupervisorJob() + Dispatchers.IO)
private val buds4 = Regex("(?i)\\boneplus buds 4(?![0-9])")

private fun Context.canTalk(): Boolean =
    Build.VERSION.SDK_INT < 31 ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

@SuppressLint("MissingPermission") // canTalk() is checked first.
private fun displayName(device: BluetoothDevice): String =
    runCatching { if (Build.VERSION.SDK_INT >= 30) device.alias else null }.getOrNull()
        ?: runCatching { device.name }.getOrNull() ?: "Earbuds"

/**
 * Wakes when Android reports the earbuds connecting or leaving (these Bluetooth broadcasts still
 * reach apps that aren't running). On connect it reads battery and noise mode in one short
 * exchange and posts the notification; on disconnect it takes it down. Then it's done: no
 * service, nothing left running.
 */
class BudsEventReceiver : BroadcastReceiver() {
    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        val connected = when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> true
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> false
            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED -> when (intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)) {
                BluetoothProfile.STATE_CONNECTED -> true
                BluetoothProfile.STATE_DISCONNECTED -> false
                else -> return
            }
            else -> return
        }
        val device = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java) ?: return
        if (!connected) {
            if (LiveBattery.running == device.address) LiveBattery.stop(context)
            ConnectNotifier.cancel(context, device.address)
            return
        }
        if (!context.canTalk() || !ConnectNotifier.enabled(context)) return
        val factoryName = runCatching { device.name }.getOrNull().orEmpty()
        if (!buds4.containsMatchIn(factoryName)) return

        // ACL and A2DP both fire for one connection: show the notification once.
        val prefs = context.getSharedPreferences("cadence", Context.MODE_PRIVATE)
        val key = "notice_at_" + device.address
        val now = System.currentTimeMillis()
        if (now - prefs.getLong(key, 0L) < 30_000L) return
        prefs.edit().putLong(key, now).apply()

        val pending = goAsync()
        val app = context.applicationContext
        work.launch {
            try {
                delay(1_200) // let the audio link settle before opening the control link
                val status = OnePlusQuick.read(device) ?: run { delay(1_500); OnePlusQuick.read(device) }
                if (status != null) ConnectNotifier.post(app, device.address, displayName(device), status)
                // Opted in to live battery: a small service now keeps the notification current.
                if (LiveBattery.wanted(app)) LiveBattery.start(app, device.address)
            } finally {
                pending.finish()
            }
        }
    }
}

/**
 * A noise button on the earbuds' notification. The tapped mode lights up at once; then one short
 * exchange sets it on the earbuds and reads back what they did (and their battery), and the
 * notification is redrawn from that. If Cadence is open and holding the earbuds' one control
 * link, the change goes through it instead. Nothing stays running afterwards.
 */
class BudsActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!context.canTalk()) return
        if (intent.action == ConnectNotifier.ACTION_REFRESH) {
            refresh(context, intent)
            return
        }
        if (intent.action != ConnectNotifier.ACTION_MODE) return
        val address = intent.getStringExtra(ConnectNotifier.EXTRA_ADDRESS) ?: return
        val mode = NoiseMode.entries.firstOrNull { it.name == intent.getStringExtra(ConnectNotifier.EXTRA_MODE) } ?: return
        val app = context.applicationContext
        val shown = ConnectNotifier.shown(app, address) ?: return
        if (shown.status.noise == mode) return
        val asked = shown.status.copy(noise = mode)

        LiveSession.ready(address)?.let { session ->
            session.setNoise(mode)
            ConnectNotifier.post(app, address, shown.name, asked, at = shown.at)
            return
        }

        if (com.shayor.cadence.BuildConfig.DEBUG) android.util.Log.d("CadenceOnePlus", "notif tap ${mode.name}: live=${LiveSession.session != null} link=${LiveSession.session?.state?.value?.link}")
        ConnectNotifier.post(app, address, shown.name, asked, working = "Switching…", at = shown.at)
        val device = runCatching { app.getSystemService(BluetoothManager::class.java)?.adapter?.getRemoteDevice(address) }.getOrNull()
        val pending = goAsync()
        work.launch {
            try {
                val fresh = device?.let { OnePlusQuick.setNoiseAndRead(it, mode) ?: run { delay(700); OnePlusQuick.setNoiseAndRead(it, mode) } }
                if (fresh != null) {
                    // The buds only report the case while a bud is in it: keep its last known level.
                    val battery = shown.status.battery.filterKeys { it == Pod.Case } + fresh.status.battery
                    ConnectNotifier.post(
                        app, address, shown.name, fresh.status.copy(battery = battery),
                        note = if (fresh.took) null else "Your earbuds only switch noise mode while you're wearing them.",
                    )
                } else {
                    ConnectNotifier.post(app, address, shown.name, shown.status, note = "Couldn't reach your earbuds. Open Cadence to try again.", at = shown.at)
                }
            } finally {
                pending.finish()
            }
        }
    }

    /**
     * The notification's refresh button: reads the levels again in one short exchange (or from
     * Cadence's own link, if it's open) and redraws. If the earbuds can't be reached, the old levels
     * stay, with their old time, and a line saying so.
     */
    private fun refresh(context: Context, intent: Intent) {
        val address = intent.getStringExtra(ConnectNotifier.EXTRA_ADDRESS) ?: return
        val app = context.applicationContext
        val shown = ConnectNotifier.shown(app, address) ?: return
        LiveSession.ready(address)?.let { session ->
            val live = session.state.value
            val battery = shown.status.battery.filterKeys { it == Pod.Case } + live.battery
            ConnectNotifier.post(app, address, shown.name, OnePlusQuick.Status(battery, live.noise ?: shown.status.noise))
            return
        }
        ConnectNotifier.post(app, address, shown.name, shown.status, working = "Reading your earbuds…", at = shown.at)
        val device = runCatching { app.getSystemService(BluetoothManager::class.java)?.adapter?.getRemoteDevice(address) }.getOrNull()
        val pending = goAsync()
        work.launch {
            try {
                val fresh = device?.let { OnePlusQuick.read(it) ?: run { delay(700); OnePlusQuick.read(it) } }
                if (fresh != null) {
                    val battery = shown.status.battery.filterKeys { it == Pod.Case } + fresh.battery
                    ConnectNotifier.post(app, address, shown.name, fresh.copy(battery = battery))
                } else {
                    ConnectNotifier.post(app, address, shown.name, shown.status, note = "Couldn't reach your earbuds. Are they out of the case?", at = shown.at)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
