package com.shayor.cadence.data

import android.app.Activity
import android.bluetooth.BluetoothDevice
import android.bluetooth.le.ScanResult
import android.companion.AssociationInfo
import android.companion.AssociationRequest
import android.companion.BluetoothDeviceFilter
import android.companion.CompanionDeviceManager
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.os.Build
import android.os.Parcelable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.IntentCompat

/**
 * Pairs new earbuds through the system's Companion Device chooser: Android scans and shows the
 * picker, so the app needs no location or scan permission.
 */
object Pairing {

    /** Returns false when the device has no companion-device support; fall back to Bluetooth settings. */
    fun start(context: Context, onPending: (IntentSender) -> Unit, onError: (String) -> Unit): Boolean {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_COMPANION_DEVICE_SETUP)) return false
        val manager = context.getSystemService(CompanionDeviceManager::class.java) ?: return false
        val request = AssociationRequest.Builder()
            .addDeviceFilter(BluetoothDeviceFilter.Builder().build())
            .setSingleDevice(false)
            .build()
        val callback = object : CompanionDeviceManager.Callback() {
            @Suppress("OVERRIDE_DEPRECATION")
            override fun onDeviceFound(intentSender: IntentSender) = onPending(intentSender) // API < 33

            override fun onAssociationPending(intentSender: IntentSender) = onPending(intentSender) // API 33+

            override fun onFailure(error: CharSequence?) {
                onError(error?.toString()?.takeIf { it.isNotBlank() } ?: "No earbuds found nearby")
            }
        }
        return runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                manager.associate(request, context.mainExecutor, callback)
            } else {
                @Suppress("DEPRECATION")
                manager.associate(request, callback, null)
            }
        }.isSuccess
    }

    fun deviceFrom(data: Intent?): BluetoothDevice? {
        data ?: return null
        if (Build.VERSION.SDK_INT >= 34) {
            IntentCompat.getParcelableExtra(data, CompanionDeviceManager.EXTRA_ASSOCIATION, AssociationInfo::class.java)
                ?.associatedDevice?.bluetoothDevice?.let { return it }
        }
        @Suppress("DEPRECATION")
        val raw = IntentCompat.getParcelableExtra(data, CompanionDeviceManager.EXTRA_DEVICE, Parcelable::class.java)
        return when (raw) {
            is BluetoothDevice -> raw
            is ScanResult -> raw.device
            else -> null
        }
    }
}

/** Returns an action that opens the system pairing chooser and reports the chosen device. */
@Composable
fun rememberPairAction(
    onDevice: (BluetoothDevice) -> Unit,
    onError: (String) -> Unit,
    onUnavailable: () -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val currentOnDevice by rememberUpdatedState(onDevice)
    val currentOnError by rememberUpdatedState(onError)
    val currentOnUnavailable by rememberUpdatedState(onUnavailable)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val device = Pairing.deviceFrom(result.data)
        if (device != null) currentOnDevice(device) else currentOnError("Couldn't read the chosen device")
    }
    return remember(context, launcher) {
        {
            val started = Pairing.start(
                context,
                onPending = { launcher.launch(IntentSenderRequest.Builder(it).build()) },
                onError = { currentOnError(it) },
            )
            if (!started) currentOnUnavailable()
        }
    }
}
