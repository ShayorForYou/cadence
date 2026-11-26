package com.shayor.buddy.data.oneplus

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import com.shayor.buddy.data.oneplus.OnePlusProtocol.C_ANC
import com.shayor.buddy.data.oneplus.OnePlusProtocol.C_BASSWAVE
import com.shayor.buddy.data.oneplus.OnePlusProtocol.C_BATTERY
import com.shayor.buddy.data.oneplus.OnePlusProtocol.C_EQ
import com.shayor.buddy.data.oneplus.OnePlusProtocol.C_MISC
import com.shayor.buddy.data.oneplus.OnePlusProtocol.C_WEAR
import com.shayor.buddy.data.oneplus.OnePlusProtocol.MISC_BASSWAVE_ON
import com.shayor.buddy.data.oneplus.OnePlusProtocol.T_NOTIFY
import com.shayor.buddy.data.oneplus.OnePlusProtocol.T_NOTIFY_ALT
import com.shayor.buddy.data.oneplus.OnePlusProtocol.T_REPLY
import com.shayor.buddy.data.oneplus.OnePlusProtocol.T_REQUEST
import com.shayor.buddy.data.oneplus.OnePlusProtocol.T_SET
import com.shayor.buddy.data.oneplus.OnePlusProtocol.bytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

enum class ControlLink { Idle, Connecting, Ready, Unavailable }

data class OnePlusState(
    val link: ControlLink = ControlLink.Idle,
    val battery: Map<Pod, Level> = emptyMap(),
    val wear: Map<Pod, Int> = emptyMap(),
    val noise: NoiseMode? = null,
    val eq: EqPreset? = null,
    val bass: BassWave? = null,
    val bassWaveOn: Boolean? = null,
)

/**
 * One control connection to OnePlus Buds 4. Reads run on an IO coroutine; setters may be called
 * from the main thread: they update state optimistically, queue the write, then read back, since an
 * ack from the buds only means "parsed", not "applied".
 */
@SuppressLint("MissingPermission") // Only started once BLUETOOTH_CONNECT is granted (BtStatus.Ready).
class OnePlusSession(private val scope: CoroutineScope) {

    private val _state = MutableStateFlow(OnePlusState())
    val state: StateFlow<OnePlusState> = _state.asStateFlow()

    private var job: Job? = null
    private var device: BluetoothDevice? = null
    private var bassWrite: Job? = null

    @Volatile private var socket: BluetoothSocket? = null
    @Volatile private var outbox: Channel<ByteArray>? = null
    private val seq = AtomicInteger(0x30)

    fun start(target: BluetoothDevice) {
        if (job?.isActive == true && device?.address == target.address) return
        stop()
        device = target
        job = scope.launch(Dispatchers.IO) { run(target) }
    }

    fun retry() {
        val target = device ?: return
        stop()
        start(target)
    }

    fun stop() {
        job?.cancel()
        job = null
        closeSocket() // unblocks a pending connect()/read()
        _state.value = OnePlusState()
    }

    // --- Controls ---

    fun setNoise(mode: NoiseMode) {
        _state.update { it.copy(noise = mode) }
        send(OnePlusProtocol.S_ANC, T_SET, bytes(0x01, 0x01, mode.raw and 0xFF, mode.raw shr 8 and 0xFF))
        readBack(C_ANC, bytes(0x01, 0x01))
    }

    fun setEq(preset: EqPreset) {
        _state.update { it.copy(eq = preset) }
        send(OnePlusProtocol.S_EQ, T_SET, bytes(preset.id))
        readBack(C_EQ)
    }

    /** Coalesces slider drags into one write per pause, so the buds aren't flooded. */
    fun setBassLevel(level: Int) {
        val current = _state.value.bass ?: return
        val clamped = level.coerceIn(current.min, current.max)
        _state.update { it.copy(bass = current.copy(level = clamped)) }
        bassWrite?.cancel()
        bassWrite = scope.launch {
            delay(140)
            send(OnePlusProtocol.S_BASSWAVE, T_SET, bytes(current.min, current.max, clamped))
            delay(300)
            send(C_BASSWAVE, T_REQUEST)
        }
    }

    /** Rings one bud. There is no stop command; the tone ends on its own after a few seconds. */
    fun ring(pod: Pod) = send(OnePlusProtocol.S_FIND, T_SET, bytes(0x01, pod.id))

    // --- Connection ---

    private suspend fun run(target: BluetoothDevice) {
        var failures = 0
        while (currentCoroutineContext().isActive && failures < MAX_FAILURES) {
            _state.update { it.copy(link = ControlLink.Connecting) }
            val talked = try {
                session(target)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            } finally {
                closeSocket()
            }
            failures = if (talked) 0 else failures + 1
            delay(if (talked) 1_000L else 1_500L * failures)
        }
        _state.value = OnePlusState(link = ControlLink.Unavailable)
    }

    /** Returns true if the buds spoke to us at all before the link ended. */
    private suspend fun session(target: BluetoothDevice): Boolean = coroutineScope {
        val s = target.createRfcommSocketToServiceRecord(OnePlusProtocol.CONTROL_UUID)
        socket = s
        s.connect() // blocking; stop() closes the socket to abort
        val output = s.outputStream
        val input = s.inputStream

        val box = Channel<ByteArray>(Channel.UNLIMITED)
        outbox = box
        val writer = launch {
            for (bytes in box) {
                output.write(bytes)
                output.flush()
            }
        }
        box.trySend(OnePlusProtocol.HELLO)
        val poller = launch {
            delay(150)
            box.trySend(OnePlusProtocol.REGISTER)
            delay(100)
            requestAll()
            while (true) {
                delay(60_000) // battery is pushed; this is only a fallback
                send(C_BATTERY, T_REQUEST)
            }
        }

        var talked = false
        val decoder = OnePlusProtocol.Decoder()
        val buffer = ByteArray(1024)
        try {
            while (isActive) {
                val n = input.read(buffer)
                if (n < 0) break
                decoder.feed(buffer, n) { frame ->
                    if (!talked) {
                        talked = true
                        _state.update { it.copy(link = ControlLink.Ready) }
                    }
                    handle(frame)
                }
            }
        } catch (_: IOException) {
            // Link dropped or closed by stop().
        } finally {
            outbox = null
            box.close()
            writer.cancel()
            poller.cancel()
        }
        talked
    }

    private fun requestAll() {
        send(C_BATTERY, T_REQUEST)
        send(C_WEAR, T_REQUEST)
        send(C_ANC, T_REQUEST, bytes(0x01, 0x01))
        send(C_EQ, T_REQUEST)
        send(C_BASSWAVE, T_REQUEST)
        send(C_MISC, T_REQUEST, bytes(0x01, MISC_BASSWAVE_ON))
    }

    private fun handle(f: OpFrame) {
        val p = f.payload
        when (f.type) {
            T_REPLY -> {
                if (p.isEmpty() || p[0].toInt() != 0) return // non-zero status: refused
                when (f.cmd) {
                    C_BATTERY -> OnePlusProtocol.parseLevels(p, 1).takeIf { it.isNotEmpty() }
                        ?.let { b -> _state.update { it.copy(battery = b) } }
                    C_WEAR -> OnePlusProtocol.parseWear(p, 1).takeIf { it.isNotEmpty() }
                        ?.let { w -> _state.update { it.copy(wear = w) } }
                    C_ANC -> OnePlusProtocol.parseAnc(p, 1)?.let { m -> _state.update { it.copy(noise = m) } }
                    C_EQ -> p.getOrNull(1)?.let { EqPreset.fromId(it.toInt() and 0xFF) }
                        ?.let { e -> _state.update { it.copy(eq = e) } }
                    C_BASSWAVE -> OnePlusProtocol.parseBass(p, 1)?.let { b -> _state.update { it.copy(bass = b) } }
                    C_MISC -> OnePlusProtocol.parseMisc(p, 1)[MISC_BASSWAVE_ON]
                        ?.let { v -> _state.update { it.copy(bassWaveOn = v == 1) } }
                }
            }

            T_NOTIFY -> if (f.cmd == OnePlusProtocol.P_TOPIC && p.isNotEmpty()) {
                when (p[0].toInt()) {
                    OnePlusProtocol.TOPIC_BATTERY -> OnePlusProtocol.parseLevels(p, 1)
                        .let { b -> if (b.isNotEmpty()) _state.update { it.copy(battery = it.battery + b) } }
                    OnePlusProtocol.TOPIC_WEAR -> OnePlusProtocol.parseWear(p, 1)
                        .let { w -> if (w.isNotEmpty()) _state.update { it.copy(wear = it.wear + w) } }
                    OnePlusProtocol.TOPIC_ANC -> OnePlusProtocol.parseAnc(p, 1)
                        ?.let { m -> _state.update { it.copy(noise = m) } }
                }
            }

            T_NOTIFY_ALT -> when (f.cmd) {
                OnePlusProtocol.P_EQ -> p.getOrNull(0)?.let { EqPreset.fromId(it.toInt() and 0xFF) }
                    ?.let { e -> _state.update { it.copy(eq = e) } }
                OnePlusProtocol.P_BASSWAVE -> OnePlusProtocol.parseBass(p, 0)
                    ?.let { b -> _state.update { it.copy(bass = b) } }
            }
        }
    }

    private fun send(cmd: Int, type: Int, payload: ByteArray = OnePlusProtocol.EMPTY) {
        val box = outbox ?: return
        box.trySend(OnePlusProtocol.encode(cmd, type, nextSeq(), payload))
    }

    private fun readBack(cmd: Int, payload: ByteArray = OnePlusProtocol.EMPTY) {
        scope.launch {
            delay(300)
            send(cmd, T_REQUEST, payload)
        }
    }

    private fun nextSeq(): Int {
        while (true) {
            val s = seq.getAndIncrement() and 0xFF
            if (s != 0xFF) return s // 0xFF is used by the buds for pushes
        }
    }

    private fun closeSocket() {
        socket?.let { runCatching { it.close() } }
        socket = null
    }

    private companion object {
        const val MAX_FAILURES = 3
    }
}
