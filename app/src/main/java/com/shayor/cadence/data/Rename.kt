package com.shayor.cadence.data

import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothStatusCodes
import android.companion.AssociationInfo
import android.companion.AssociationRequest
import android.companion.BluetoothDeviceFilter
import android.companion.CompanionDeviceManager
import android.content.Context
import android.content.IntentSender
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Renames a paired device the way HeyMelody does: Android's own name for it
 * (BluetoothDevice#setAlias), which then shows everywhere on this phone (Bluetooth settings,
 * notifications, other apps). The earbuds keep announcing their factory name to other phones;
 * no app can change that.
 *
 * Android 12+ only lets an app set the name of a device it manages, so the first rename asks
 * once, with the system's "Allow Cadence to manage …?" prompt, then remembers.
 */
@Composable
fun rememberRenamer(onResult: (renamed: Boolean, message: String?) -> Unit): (address: String, name: String) -> Unit {
    val context = LocalContext.current
    val pending = remember { arrayOfNulls<Pair<String, String>>(1) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val job = pending[0]
        pending[0] = null
        if (result.resultCode == Activity.RESULT_OK && job != null) {
            val ok = applyAlias(context, job.first, job.second)
            onResult(ok, if (ok) null else "Couldn't rename the earbuds")
        } else {
            onResult(false, null) // cancelled
        }
    }
    return remember(context) {
        { address, name ->
            when {
                Build.VERSION.SDK_INT < 31 -> onResult(false, "Renaming needs Android 12 or newer")
                applyAlias(context, address, name) -> onResult(true, null)
                else -> {
                    pending[0] = address to name
                    associate(context, address,
                        onPending = { sender -> launcher.launch(IntentSenderRequest.Builder(sender).build()) },
                        onCreated = {
                            val job = pending[0]
                            pending[0] = null
                            val ok = job != null && applyAlias(context, job.first, job.second)
                            onResult(ok, if (ok) null else "Couldn't rename the earbuds")
                        },
                        onFailed = { pending[0] = null; onResult(false, "Couldn't rename the earbuds") },
                    )
                }
            }
        }
    }
}

@SuppressLint("MissingPermission") // Only reached once BLUETOOTH_CONNECT is granted.
private fun applyAlias(context: Context, address: String, name: String): Boolean {
    if (Build.VERSION.SDK_INT < 31) return false
    val device: BluetoothDevice = runCatching {
        context.getSystemService(BluetoothManager::class.java)?.adapter?.getRemoteDevice(address)
    }.getOrNull() ?: return false
    return runCatching { device.setAlias(name) == BluetoothStatusCodes.SUCCESS }.getOrDefault(false)
}

@RequiresApi(31)
private fun associate(
    context: Context,
    address: String,
    onPending: (IntentSender) -> Unit,
    onCreated: () -> Unit,
    onFailed: () -> Unit,
) {
    val cdm = context.getSystemService(CompanionDeviceManager::class.java) ?: return onFailed()
    val request = AssociationRequest.Builder()
        .addDeviceFilter(BluetoothDeviceFilter.Builder().setAddress(address).build())
        .setSingleDevice(true)
        .build()
    val callback = object : CompanionDeviceManager.Callback() {
        override fun onAssociationPending(intentSender: IntentSender) = onPending(intentSender)
        override fun onAssociationCreated(associationInfo: AssociationInfo) = onCreated()
        @Deprecated("Pre-33 callback")
        override fun onDeviceFound(intentSender: IntentSender) = onPending(intentSender)
        override fun onFailure(error: CharSequence?) = onFailed()
    }
    runCatching {
        if (Build.VERSION.SDK_INT >= 33) {
            cdm.associate(request, context.mainExecutor, callback)
        } else {
            @Suppress("DEPRECATION")
            cdm.associate(request, callback, null)
        }
    }.onFailure { onFailed() }
}
