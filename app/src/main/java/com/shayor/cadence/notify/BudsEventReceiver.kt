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
import com.shayor.cadence.data.oneplus.OnePlusQuick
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
 * Wakes when Android reports the earbuds connecting (these Bluetooth broadcasts still reach
 * apps that aren't running), reads battery and noise mode in one short exchange, and posts the
 * summary. Then it's done: no service, nothing left running.
 */
class BudsEventReceiver : BroadcastReceiver() {
    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        val connected = when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> true
            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED ->
                intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1) == BluetoothProfile.STATE_CONNECTED
            else -> false
        }
        if (!connected || !context.canTalk() || !ConnectNotifier.enabled(context)) return
        val device = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java) ?: return
        val factoryName = runCatching { device.name }.getOrNull().orEmpty()
        if (!buds4.containsMatchIn(factoryName)) return

        // ACL and A2DP both fire for one connection: show the summary once.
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
            } finally {
                pending.finish()
            }
        }
    }
}
