package com.shayor.cadence.data

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PairState { Idle, Pairing, Paired, Failed }

data class NearbyDevice(
    val address: String,
    val name: String,
    val kind: DeviceKind,
    val rssi: Int?,
    val pair: PairState = PairState.Idle,
)

/**
 * Classic Bluetooth discovery for Cadence's own pairing sheet. Only named audio outputs are listed,
 * in the order they were found so rows never jump around. Main thread only.
 */
@SuppressLint("MissingPermission") // Callers check BLUETOOTH_SCAN / BLUETOOTH_CONNECT first.
class DeviceScanner(context: Context, private val onPaired: (String) -> Unit) {

    private val context = context.applicationContext
    private val adapter: BluetoothAdapter? =
        this.context.getSystemService(BluetoothManager::class.java)?.adapter

    private val found = LinkedHashMap<String, NearbyDevice>()
    private var registered = false

    private val _nearby = MutableStateFlow<List<NearbyDevice>>(emptyList())
    val nearby: StateFlow<List<NearbyDevice>> = _nearby.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                BluetoothAdapter.ACTION_DISCOVERY_STARTED -> _scanning.value = true
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> _scanning.value = false
                BluetoothDevice.ACTION_FOUND, BluetoothDevice.ACTION_NAME_CHANGED -> onFound(intent)
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> onBondChanged(intent)
            }
        }
    }

    fun start() {
        val adapter = adapter ?: return
        if (!registered) {
            val filter = IntentFilter().apply {
                addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothDevice.ACTION_NAME_CHANGED)
                addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            }
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
            registered = true
        }
        // Keep rows that are mid-pairing; clear the rest for a fresh look around.
        found.values.removeAll { it.pair == PairState.Idle || it.pair == PairState.Failed }
        publish()
        runCatching {
            if (adapter.isDiscovering) adapter.cancelDiscovery()
            _scanning.value = adapter.startDiscovery()
        }.onFailure { _scanning.value = false }
    }

    fun stop() {
        runCatching { adapter?.cancelDiscovery() }
        _scanning.value = false
        if (registered) {
            runCatching { context.unregisterReceiver(receiver) }
            registered = false
        }
        found.clear()
        publish()
    }

    fun pair(address: String) {
        val adapter = adapter ?: return
        val entry = found[address] ?: return
        if (entry.pair == PairState.Pairing || entry.pair == PairState.Paired) return
        runCatching { adapter.cancelDiscovery() } // discovery makes pairing slow and flaky
        found[address] = entry.copy(pair = PairState.Pairing)
        publish()
        val started = runCatching { adapter.getRemoteDevice(address).createBond() }.getOrDefault(false)
        if (!started) {
            found[address] = entry.copy(pair = PairState.Failed)
            publish()
        }
    }

    private fun onFound(intent: Intent) {
        val device = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            ?: return
        val existing = found[device.address]
        if (existing == null && runCatching { device.bondState }.getOrNull() == BluetoothDevice.BOND_BONDED) return

        val name = intent.getStringExtra(BluetoothDevice.EXTRA_NAME)
            ?: runCatching { device.name }.getOrNull()
        if (name.isNullOrBlank()) return // nameless addresses are noise to a person

        val cls = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_CLASS, BluetoothClass::class.java)
            ?: runCatching { device.bluetoothClass }.getOrNull()
        if (!DeviceKinds.isAudioOutput(name, cls)) return

        val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE)
            .takeIf { it != Short.MIN_VALUE }?.toInt()
        found[device.address] = existing?.copy(
            name = name,
            kind = DeviceKinds.kindOf(name, cls?.deviceClass),
            rssi = rssi ?: existing.rssi,
        ) ?: NearbyDevice(device.address, name, DeviceKinds.kindOf(name, cls?.deviceClass), rssi)
        publish()
    }

    private fun onBondChanged(intent: Intent) {
        val device = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            ?: return
        val entry = found[device.address] ?: return
        val next = when (intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)) {
            BluetoothDevice.BOND_BONDING -> PairState.Pairing
            BluetoothDevice.BOND_BONDED -> PairState.Paired
            BluetoothDevice.BOND_NONE -> if (entry.pair == PairState.Pairing) PairState.Failed else entry.pair
            else -> entry.pair
        }
        if (next == entry.pair) return
        found[device.address] = entry.copy(pair = next)
        publish()
        if (next == PairState.Paired) onPaired(device.address)
    }

    private fun publish() {
        _nearby.value = found.values.toList()
    }
}
