package com.shayor.cadence.data.oneplus

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import com.shayor.cadence.data.oneplus.OnePlusProtocol.bytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * One-shot conversations with OnePlus Buds 4, for when Cadence isn't open (the connect
 * notification and its buttons). Each call opens the control link, does one thing and closes
 * it again; a watchdog closes it after a few seconds whatever happens, so nothing lingers.
 */
@SuppressLint("MissingPermission") // Callers check BLUETOOTH_CONNECT first.
object OnePlusQuick {

    data class Status(val battery: Map<Pod, Level>, val noise: NoiseMode?)

    /** Battery and noise mode, or null if the buds didn't answer in time. */
    suspend fun read(device: BluetoothDevice): Status? = withLink(device) { socket ->
        val out = socket.outputStream
        out.write(OnePlusProtocol.HELLO)
        out.flush()
        delay(150)
        out.write(OnePlusProtocol.encode(OnePlusProtocol.C_BATTERY, OnePlusProtocol.T_REQUEST, 0x31))
        out.write(OnePlusProtocol.encode(OnePlusProtocol.C_ANC, OnePlusProtocol.T_REQUEST, 0x32, bytes(0x01, 0x01)))
        out.flush()

        var battery: Map<Pod, Level>? = null
        var noise: NoiseMode? = null
        var ancSeen = false
        val decoder = OnePlusProtocol.Decoder()
        val buffer = ByteArray(1024)
        val input = socket.inputStream
        while (battery == null || !ancSeen) {
            val n = input.read(buffer)
            if (n < 0) break
            decoder.feed(buffer, n) { f ->
                if (f.type == OnePlusProtocol.T_REPLY && f.payload.firstOrNull()?.toInt() == 0) {
                    when (f.cmd) {
                        OnePlusProtocol.C_BATTERY -> battery = OnePlusProtocol.parseLevels(f.payload, 1)
                        OnePlusProtocol.C_ANC -> { noise = OnePlusProtocol.parseAnc(f.payload, 1); ancSeen = true }
                    }
                }
            }
        }
        battery?.let { Status(it, noise) }
    }

    /** Sets the noise mode; true once the buds acknowledged it. */
    suspend fun setNoise(device: BluetoothDevice, mode: NoiseMode): Boolean = withLink(device) { socket ->
        val out = socket.outputStream
        out.write(OnePlusProtocol.HELLO)
        out.flush()
        delay(150)
        out.write(
            OnePlusProtocol.encode(
                OnePlusProtocol.S_ANC, OnePlusProtocol.T_SET, 0x33,
                bytes(0x01, 0x01, mode.raw and 0xFF, mode.raw shr 8 and 0xFF),
            ),
        )
        out.flush()
        val decoder = OnePlusProtocol.Decoder()
        val buffer = ByteArray(512)
        var acked = false
        while (!acked) {
            val n = socket.inputStream.read(buffer)
            if (n < 0) break
            decoder.feed(buffer, n) { f ->
                if (f.cmd == OnePlusProtocol.S_ANC && f.type == 0x84) acked = f.payload.firstOrNull()?.toInt() == 0
            }
        }
        acked
    } ?: false

    private suspend fun <T> withLink(device: BluetoothDevice, block: suspend (BluetoothSocket) -> T): T? =
        withContext(Dispatchers.IO) {
            val socket = runCatching { device.createRfcommSocketToServiceRecord(OnePlusProtocol.CONTROL_UUID) }
                .getOrNull() ?: return@withContext null
            coroutineScope {
                // Blocking connect/read can't be cancelled; closing the socket unblocks them.
                val watchdog = launch { delay(5_000); runCatching { socket.close() } }
                try {
                    socket.connect()
                    block(socket)
                } catch (_: IOException) {
                    null
                } finally {
                    watchdog.cancel()
                    runCatching { socket.close() }
                }
            }
        }
}
